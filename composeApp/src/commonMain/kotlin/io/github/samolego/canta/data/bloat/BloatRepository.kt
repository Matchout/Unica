package io.github.samolego.canta.data.bloat

import io.github.samolego.canta.util.DeviceProfile

import io.github.samolego.canta.data.AppBlobStorage
import io.github.samolego.canta.data.CantaSettings
import io.github.samolego.canta.data.app.AppBadgeInfo
import io.github.samolego.canta.generated.resources.*
import io.github.samolego.canta.util.SafetyRules
import io.github.samolego.canta.util.SafetyStatus
import io.github.samolego.canta.util.liteDeviceProfile
import io.github.samolego.canta.util.possiblyApplies
import io.ktor.client.HttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.jetbrains.compose.resources.getString

const val DEFAULT_BLOAT_URL = "https://raw.githubusercontent.com/Universal-Debloater-Alliance/universal-android-debloater-next-generation/main/resources/assets/uad_lists.json"
const val DEFAULT_BLOAT_COMMITS_URL = "https://api.github.com/repos/Universal-Debloater-Alliance/universal-android-debloater-next-generation/commits?path=resources%2Fassets%2Fuad_lists.json"

data class BloatData(internal val description: String?, internal val badgeInfo: AppBadgeInfo?)

class BloatRepository() {
    @Suppress("UNUSED_PARAMETER")
    constructor(client: HttpClient, cache: AppBlobStorage, settings: CantaSettings) : this()

    private data class Snapshot(val data: Map<String, BloatData>, val critical: Set<String>, val languageKey: Pair<String, String>, val reusable: Boolean)
    private data class Inputs(val entries: Map<String, BloatData>, val rules: SafetyRules)
    private var inputs: Inputs? = null
    private var reliableProfile: DeviceProfile? = null
    private val cacheMutex = Mutex()
    private var cached: Snapshot? = null

    fun isCriticalPackage(packageName: String): Boolean = cached?.critical?.contains(packageName) == true

    suspend fun load(): Map<String, BloatData> = cacheMutex.withLock {
        // Resolve UI strings outside the CPU-bound parser. Cache only successful reads.
        val warningCritical = getString(Res.string.lite_rule_critical)
        val warningRisky = getString(Res.string.lite_rule_risky)
        val languageKey = warningCritical to warningRisky
        cached?.takeIf { it.languageKey == languageKey && it.reusable }?.let { return@withLock it.data }
        val static = inputs ?: run {
            val raw = Res.readBytes("files/lite_bloat.json").decodeToString()
            val rulesRaw = Res.readBytes(SafetyRules.RESOURCE_PATH).decodeToString()
            withContext(Dispatchers.Default) {
            val data = Json.parseToJsonElement(raw) as JsonObject
            val entries = data.mapValues { (_, item) ->
                val entry = item as JsonObject
                BloatData(
                    description = (entry["description"] as? JsonPrimitive)?.content,
                    badgeInfo = (entry["removal"] as? JsonPrimitive)?.content?.let { AppBadgeInfo.byNameIgnoreCaseOrNull(it) },
                )
            }
            val rules = SafetyRules(rulesRaw)
            check(rules.all.isNotEmpty() && entries.isNotEmpty()) { "Missing offline safety data" }
            Inputs(entries, rules)
            }.also { inputs = it }
        }
        val profile = reliableProfile ?: checkNotNull(liteDeviceProfile()) { "Device safety profile unavailable" }
            .also { if (it.litePropertiesReliable) reliableProfile = it }
        val result = withContext(Dispatchers.Default) {
            val entries = static.entries.toMutableMap()
            val rules = static.rules
            val critical = mutableSetOf<String>()
            for ((pkg, group) in rules.all.groupBy { it.pkg }) {
                val restrictive = group.filter { it.safety != SafetyStatus.SAFE && it.possiblyApplies(profile) }
                val rule = restrictive.firstOrNull { it.safety == SafetyStatus.CRITICAL }
                    ?: restrictive.firstOrNull() ?: continue
                val previous = entries[pkg]
                val isCritical = rule.safety == SafetyStatus.CRITICAL
                if (isCritical) critical.add(pkg)
                val badge = if (isCritical || previous?.badgeInfo == AppBadgeInfo.UNSAFE) AppBadgeInfo.UNSAFE else AppBadgeInfo.EXPERT
                val warning = if (isCritical) warningCritical else warningRisky
                val description = listOfNotNull(previous?.description, warning, rule.why.takeIf { it.isNotBlank() }).joinToString("\n\n")
                entries[pkg] = BloatData(description, badge)
            }
            Snapshot(entries.toMap(), critical.toSet(), languageKey, profile.litePropertiesReliable)
        }
        cached = result
        result.data
    }
}
