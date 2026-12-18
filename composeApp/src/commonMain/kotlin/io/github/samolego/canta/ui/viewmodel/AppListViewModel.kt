package io.github.samolego.canta.ui.viewmodel

import io.github.samolego.canta.generated.resources.*

import kotlinx.coroutines.delay

import androidx.compose.runtime.snapshots.Snapshot

import androidx.compose.runtime.mutableStateMapOf

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.samolego.canta.CANTA_PACKAGE_NAME
import io.github.samolego.canta.core.CantaHandler
import io.github.samolego.canta.data.app.AppBadgeInfo
import io.github.samolego.canta.data.app.AppInfo
import io.github.samolego.canta.data.app.Filter
import io.github.samolego.canta.data.bloat.BloatData
import io.github.samolego.canta.data.bloat.BloatRepository
import io.github.samolego.canta.generated.resources.Res
import io.github.samolego.canta.generated.resources.canta_description
import io.github.samolego.canta.ui.AppsType
import io.github.samolego.canta.util.LogUtils
import io.github.samolego.canta.util.currentTimeMillis
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString

enum class AppOperationStopReason { PROTECTED, CONNECTION_CHANGED, SAFETY_CHECK_FAILED, INTERRUPTED }

data class AppOperationSummary(
    val succeeded: Int,
    val unconfirmedPackages: List<String>,
    val blocked: Boolean = false,
    val stopReason: AppOperationStopReason? = null,
)

/** State and operation boundary; called from the main/UI dispatcher. */
class AppListViewModel(
    private val cantaHandler: CantaHandler,
    private val bloatRepository: BloatRepository,
) : ViewModel() {
    companion object {
        private const val TAG = "AppListViewModel"
        private const val ICON_APPLY_BATCH = 20
        private const val ICON_APPLY_INTERVAL_MS = 100L
        private const val UAD_CREDIT =
            "Universal Debloater Alliance (https://github.com/Universal-Debloater-Alliance/universal-android-debloater-next-generation)"
        // This is deliberately not a claim that any other package is safe.
        private val alwaysProtected = setOf(
            CANTA_PACKAGE_NAME, "moe.shizuku.privileged.api", "rikka.shizuku", "android", "com.android.systemui",
            "com.android.providers.settings", "com.android.permissioncontroller", "com.google.android.permissioncontroller",
        )
    }

    private val _apps = mutableStateListOf<AppInfo>()
    private val icons = mutableStateMapOf<String, androidx.compose.runtime.MutableState<ImageBitmap?>>()
    private var iconPriority = emptyList<String>()

    fun updateIconPriority(packages: List<String>) {
        iconPriority = packages.distinct()
    }

    fun appWithIcon(app: AppInfo): AppInfo {
        val icon = icons[app.packageName]?.value ?: app.icon
        return if (icon == null || icon === app.icon) app else app.withIcon(icon)
    }
    val apps: List<AppInfo> get() = _apps
    val selectedApps = mutableStateSetOf<String>()
    var searchQuery by mutableStateOf("")
    var onlySystem by mutableStateOf(true)
    var selectedFilter by mutableStateOf(Filter.any)
    var isLoading by mutableStateOf(false)
        private set
    var isLoadingBadges by mutableStateOf(false)
        private set
    private var packageListReady by mutableStateOf(false)
    var safetyReady by mutableStateOf(false)
        private set
    var hasSafetySnapshot by mutableStateOf(false)
        private set
    var isOperating by mutableStateOf(false)
        private set
    var isChangingUser by mutableStateOf(false)
        private set
    private var loadedUserId: Int? = null
    private var loadJob: Job? = null
    private var loadGeneration = 0L
    private var dynamicProtected by mutableStateOf(emptySet<String>())
    var roleProtectionUnavailable by mutableStateOf(false)
        private set
    var roleAuthorizationRequired by mutableStateOf(false)
        private set
    private var pendingForcedRefresh = false
    private var indexByPackage = emptyMap<String, Int>()

    // Order is established once when package metadata arrives, not per icon/selection update.
    // Selection review must include selected packages even if the search/filter changes.
    val selectedAppsSorted by derivedStateOf { _apps.filter { it.packageName in selectedApps } }
    val appList by derivedStateOf {
        val query = searchQuery.trim()
        _apps.filter { app ->
            selectedFilter.shouldShow(app) && (app.isSystemApp || !onlySystem) &&
                (query.isEmpty() || app.name.contains(query, true) || app.packageName.contains(query, true))
        }
    }

    fun canAct(type: AppsType): Boolean = packageListReady && !isOperating && !isChangingUser &&
        loadedUserId == cantaHandler.selectedUserId && (type == AppsType.UNINSTALLED || safetyReady)

    private fun allowed(app: AppInfo, type: AppsType, allowUnsafe: Boolean): Boolean {
        if (!type.matches(app) || app.packageName == CANTA_PACKAGE_NAME) return false
        if (type == AppsType.UNINSTALLED) return true
        if (app.packageName in alwaysProtected || app.packageName in dynamicProtected ||
            bloatRepository.isCriticalPackage(app.packageName)) return false
        if (app.isSystemApp && app.badgeInfo == null) return allowUnsafe
        return allowUnsafe || app.badgeInfo != AppBadgeInfo.UNSAFE
    }

    fun uninstallRestriction(app: AppInfo, allowUnsafe: Boolean): org.jetbrains.compose.resources.StringResource? {
        val current = indexByPackage[app.packageName]?.let { _apps.getOrNull(it) } ?: return Res.string.lite_safety_unavailable
        if (current.isUninstalled) return null
        return when {
            !safetyReady -> when {
                roleAuthorizationRequired -> Res.string.lite_safety_auth_required
                roleProtectionUnavailable -> Res.string.lite_role_unavailable
                else -> Res.string.lite_safety_unavailable
            }
            current.packageName in alwaysProtected || current.packageName in dynamicProtected ||
                bloatRepository.isCriticalPackage(current.packageName) -> Res.string.lite_stop_protected_detail
            !allowUnsafe && current.isSystemApp && current.badgeInfo == null -> Res.string.lite_unknown_disabled
            !allowUnsafe && current.badgeInfo == AppBadgeInfo.UNSAFE -> Res.string.lite_unsafe_disabled
            else -> null
        }
    }

    fun canSelect(app: AppInfo, type: AppsType, allowUnsafe: Boolean): Boolean =
        canAct(type) && allowed(app, type, allowUnsafe)

    fun loadApps(): Job = loadApps(force = false)

    fun loadApps(force: Boolean): Job {
        if (isOperating || isChangingUser) {
            if (force) pendingForcedRefresh = true
            return Job().apply { complete() }
        }
        val refreshForced = force || pendingForcedRefresh
        pendingForcedRefresh = false
        val old = loadJob
        if (!refreshForced && old?.isActive == true && (isLoading || isLoadingBadges)) return old
        safetyReady = false
        packageListReady = false
        isLoading = true
        isLoadingBadges = true
        val generation = ++loadGeneration
        old?.cancel()
        return viewModelScope.launch {
            old?.join()
            if (generation == loadGeneration) load(generation)
        }.also { loadJob = it }
    }

    suspend fun selectUser(id: Int) {
        if (isOperating || isChangingUser) return
        isChangingUser = true
        ++loadGeneration
        safetyReady = false
        packageListReady = false
        try {
            loadJob?.cancelAndJoin()
            Snapshot.withMutableSnapshot {
                selectedApps.clear()
                _apps.clear()
                icons.clear()
            }
            iconPriority = emptyList()
            indexByPackage = emptyMap()
            loadedUserId = null
            hasSafetySnapshot = false
            dynamicProtected = emptySet()
            roleProtectionUnavailable = false
            roleAuthorizationRequired = false
            cantaHandler.selectUser(id)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            LogUtils.e(TAG, "Failed to change user: ${error.message}")
        } finally {
            isChangingUser = false
            loadApps()
        }
    }

    private suspend fun load(generation: Long) = coroutineScope {
        isLoading = true
        isLoadingBadges = true
        safetyReady = false
        packageListReady = false
        try {
            val start = currentTimeMillis()
            val user = cantaHandler.selectedUserId
            val all = cantaHandler.loadApps().distinctBy { it.packageName }
            val sameUser = loadedUserId == user
            val previous = if (sameUser) _apps.associateBy { it.packageName } else emptyMap()
            val ordered = withContext(Dispatchers.Default) {
                all.sortedWith(compareBy<AppInfo> { it.name.lowercase() }.thenBy { it.packageName })
            }
            // Do not reuse another user's rows or an earlier version's icon.
            val reusable = ordered.filter { app ->
                previous[app.packageName]?.let { it.versionCode == app.versionCode && it.versionName == app.versionName } == true
            }.map { it.packageName }.toSet()
            val next = ordered.map { app ->
                val old = previous[app.packageName]?.takeIf { app.packageName in reusable }
                val metadata = app.copy(icon = null, bloatData = old?.bloatData)
                if (old != null && old == metadata) old else metadata
            }
            Snapshot.withMutableSnapshot {
                (icons.keys - reusable).forEach { icons.remove(it) }
                ordered.forEach { app ->
                    val slot = icons[app.packageName]
                    if (slot == null) icons[app.packageName] = mutableStateOf<ImageBitmap?>(app.icon)
                    else app.icon?.let { slot.value = it }
                }
                if (_apps.size == next.size && _apps.indices.all { _apps[it].packageName == next[it].packageName }) {
                    for (i in next.indices) if (_apps[i] != next[i]) _apps[i] = next[i]
                } else {
                    // Membership/order changes are one atomic snapshot, not an observable empty list.
                    _apps.clear()
                    _apps.addAll(next)
                }
                if (!sameUser) selectedApps.clear()
                else selectedApps.retainAll(next.filter { app ->
                    app.packageName in reusable && previous[app.packageName]?.isUninstalled == app.isUninstalled
                }.map { it.packageName }.toSet())
            }
            indexByPackage = _apps.mapIndexed { index, app -> app.packageName to index }.toMap()
            loadedUserId = user
            packageListReady = user == cantaHandler.selectedUserId
            isLoading = false
            LogUtils.i(TAG, "Loaded ${all.size} packages in ${currentTimeMillis() - start}ms")
            val badgesStart = currentTimeMillis()
            val risksReady = try {
                applyBloatData(bloatRepository.load())
                true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                LogUtils.e(TAG, "Risk data load failed: ${error.message}")
                false
            }
            roleProtectionUnavailable = false
            roleAuthorizationRequired = false
            val rolesReady = try {
                roleAuthorizationRequired = !cantaHandler.isAuthorized
                if (roleAuthorizationRequired) false else {
                    dynamicProtected = cantaHandler.dynamicProtectedPackages()
                    true
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                roleProtectionUnavailable = true
                LogUtils.w(TAG, "Critical role protection unavailable: ${error.message}")
                false
            }
            // Never keep a destructive selection when its safety state is uncertain.
            val forbidden = _apps.filter { !it.isUninstalled &&
                (!risksReady || !rolesReady || it.packageName in alwaysProtected ||
                    it.packageName in dynamicProtected || bloatRepository.isCriticalPackage(it.packageName)) }
                .map { it.packageName }.toSet()
            selectedApps.removeAll(forbidden)
            safetyReady = risksReady && rolesReady && user == cantaHandler.selectedUserId && generation == loadGeneration
            hasSafetySnapshot = risksReady && user == cantaHandler.selectedUserId && generation == loadGeneration
            isLoadingBadges = false
            LogUtils.i(TAG, "Loaded safety data in ${currentTimeMillis() - badgesStart}ms")
            val missing = _apps.filter { icons[it.packageName]?.value == null }.map { it.packageName }.toSet()
            if (missing.isNotEmpty()) {
                try {
                    streamIcons(missing)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    // An icon is cosmetic, not a reason to invalidate safety data.
                    LogUtils.w(TAG, "Icon loading failed: ${error.message}")
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            if (generation == loadGeneration) safetyReady = false
            LogUtils.e(TAG, "Package or safety-data load failed: ${error.message}")
        } finally {
            // A cancelled older icon/refresh job must not clear a new refresh's loading flags.
            if (generation == loadGeneration) {
                isLoading = false
                isLoadingBadges = false
            }
        }
    }

    private suspend fun applyBloatData(bloat: Map<String, BloatData>) {
        val own = BloatData(description = getString(Res.string.canta_description, UAD_CREDIT), badgeInfo = null)
        Snapshot.withMutableSnapshot {
            for (index in _apps.indices) {
                val app = _apps[index]
                val data = if (app.packageName == CANTA_PACKAGE_NAME) own else bloat[app.packageName]
                if (data != app.bloatData) _apps[index] = app.copy(bloatData = data)
            }
        }
    }

    private suspend fun streamIcons(missing: Set<String>) {
        val remaining = missing.toMutableSet()
        // Give the newly composed list a frame to report visible rows. No delay to safety loading.
        delay(16)
        while (remaining.isNotEmpty()) {
            val visible = iconPriority.filter { it in remaining }
            val batch = (if (visible.isNotEmpty()) visible.take(24) else remaining.take(24)).toSet()
            remaining.removeAll(batch)
            val chunk = mutableMapOf<String, ImageBitmap>()
            var lastApplied = currentTimeMillis()
            cantaHandler.loadIcons(batch).collect { (packageName, icon) ->
                if (packageName in batch) chunk[packageName] = icon
                if (chunk.size >= ICON_APPLY_BATCH || currentTimeMillis() - lastApplied >= ICON_APPLY_INTERVAL_MS) {
                    applyIcons(chunk)
                    chunk.clear()
                    lastApplied = currentTimeMillis()
                }
            }
            applyIcons(chunk)
        }
    }

    private fun applyIcons(loaded: Map<String, ImageBitmap>) {
        Snapshot.withMutableSnapshot {
            for ((pkg, icon) in loaded) {
                if (pkg in indexByPackage) icons[pkg]?.let { slot -> if (slot.value == null) slot.value = icon }
            }
        }
    }

    /** Confirmed immutable batch. Preflight the entire batch before the first write. */
    suspend fun applyToSelected(
        type: AppsType, resetToFactory: Boolean = false,
        packageNames: List<String>, expectedUser: Int?, allowUnsafe: Boolean,
    ): AppOperationSummary {
        val requested = packageNames.distinct()
        fun blocked(reason: AppOperationStopReason? = null) = AppOperationSummary(0, requested, blocked = true, stopReason = reason)
        if (requested.isEmpty() || !canAct(type) || !cantaHandler.isAuthorized ||
            expectedUser != cantaHandler.selectedUserId || selectedApps.toSet() != requested.toSet()) return blocked()
        isOperating = true // Main dispatcher: no suspension before this guard.
        var attempted = false
        var stopReason: AppOperationStopReason? = null
        var latestProtected = dynamicProtected
        val pending = requested.toMutableSet()
        try {
            // Stop cosmetic work before a privileged package snapshot.
            loadJob?.cancelAndJoin()
            val risk = if (type == AppsType.INSTALLED) bloatRepository.load() else emptyMap()
            val fresh = cantaHandler.loadAppsForPreflight().associateBy { it.packageName }
            if (type == AppsType.INSTALLED) {
                latestProtected = cantaHandler.dynamicProtectedPackages()
                dynamicProtected = latestProtected
            }
            if (expectedUser != cantaHandler.selectedUserId || !cantaHandler.isAuthorized)
                return blocked(AppOperationStopReason.CONNECTION_CHANGED)
            if (selectedApps.toSet() != requested.toSet()) return blocked()
            if (type == AppsType.INSTALLED && requested.any { pkg ->
                    pkg in latestProtected || pkg in alwaysProtected || bloatRepository.isCriticalPackage(pkg)
                }) return blocked(AppOperationStopReason.PROTECTED)
            if (requested.any { pkg ->
                    val app = fresh[pkg] ?: return@any true
                    val checkedApp = app.copy(bloatData = risk[pkg])
                    val displayed = indexByPackage[pkg]?.let { _apps.getOrNull(it) }
                    !allowed(checkedApp, type, allowUnsafe) ||
                        (type == AppsType.INSTALLED && (displayed == null ||
                            displayed.badgeInfo != checkedApp.badgeInfo || displayed.isSystemApp != checkedApp.isSystemApp))
                }) {
                LogUtils.w(TAG, "Batch refused: one or more packages failed final safety/state checks")
                return blocked()
            }
            for (pkg in requested) {
                if (!cantaHandler.isAuthorized || expectedUser != cantaHandler.selectedUserId) {
                    stopReason = AppOperationStopReason.CONNECTION_CHANGED
                    break
                }
                if (type == AppsType.INSTALLED) {
                    latestProtected = try {
                        cantaHandler.dynamicProtectedPackages()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        LogUtils.w(TAG, "Role recheck failed: ${error.message}")
                        stopReason = AppOperationStopReason.SAFETY_CHECK_FAILED
                        break
                    }
                    if (!cantaHandler.isAuthorized || expectedUser != cantaHandler.selectedUserId) {
                        stopReason = AppOperationStopReason.CONNECTION_CHANGED
                        break
                    }
                    if (pkg in latestProtected) {
                        stopReason = AppOperationStopReason.PROTECTED
                        break
                    }
                }
                attempted = true
                val results = when (type) {
                    AppsType.INSTALLED -> cantaHandler.uninstallApps(listOf(pkg), resetToFactory)
                    AppsType.UNINSTALLED -> cantaHandler.reinstallApps(listOf(pkg))
                }
                results.collect { result ->
                    if (result.packageName == pkg && result.success && pending.remove(pkg)) {
                        val index = indexByPackage[pkg]
                        if (index != null) _apps[index] = _apps[index].withUninstalled(type == AppsType.INSTALLED)
                        selectedApps.remove(pkg)
                    } else if (!result.success) {
                        LogUtils.w(TAG, "Operation '${result.packageName}' failed: ${result.message} (${result.status})")
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            LogUtils.e(TAG, "Batch interrupted: ${error.message}")
            stopReason = if (!cantaHandler.isAuthorized || expectedUser != cantaHandler.selectedUserId)
                AppOperationStopReason.CONNECTION_CHANGED else AppOperationStopReason.INTERRUPTED
        } finally {
            if (type == AppsType.INSTALLED) dynamicProtected = latestProtected
            isOperating = false
            // Reconcile package state after writes or a failed/changed preflight.
            loadApps()
        }
        return AppOperationSummary(requested.size - pending.size, pending.toList(), blocked = !attempted, stopReason = stopReason)
    }
}
