package io.github.samolego.canta.util

import android.os.Build
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible

private fun readLiteProperties(): Map<String, String> {
    val process = ProcessBuilder("/system/bin/getprop").redirectErrorStream(true).start()
    val reader = FutureTask<String> { process.inputStream.bufferedReader().use { it.readText() } }
    try {
        Thread(reader, "unica-getprop").apply { isDaemon = true; start() }
        check(process.waitFor(3, TimeUnit.SECONDS)) { "ROM property query timed out" }
        check(process.exitValue() == 0) { "ROM property query failed" }
        return parseGetprop(reader.get(1, TimeUnit.SECONDS), LOCAL_PROP_KEYS)
    } finally {
        if (process.isAlive) process.destroyForcibly()
        reader.cancel(true)
    }
}

internal actual suspend fun liteDeviceProfile(): DeviceProfile? = runInterruptible(Dispatchers.IO) {
    val props = try {
        readLiteProperties()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (interrupted: InterruptedException) {
        throw interrupted
    } catch (_: Exception) {
        emptyMap()
    }
    val reportedSdk = props["ro.build.version.sdk"]?.toIntOrNull()
    check(reportedSdk == null || reportedSdk == Build.VERSION.SDK_INT) { "Conflicting device SDK" }
    fun known(value: String?) = !value.isNullOrBlank() && !value.equals("unknown", ignoreCase = true)
    fun identity(key: String, fallback: String): String {
        val reported = props[key]
        // A disagreement is uncertainty, not evidence for excluding a rule.
        return when {
            known(reported) && known(fallback) && !reported.equals(fallback, ignoreCase = true) -> "unknown"
            known(reported) -> reported.orEmpty()
            known(fallback) -> fallback
            else -> "unknown"
        }
    }
    val brand = identity("ro.product.brand", Build.BRAND)
    val manufacturer = identity("ro.product.manufacturer", Build.MANUFACTURER)
    val device = identity("ro.product.device", Build.DEVICE)
    val context = if (props.isEmpty()) DeviceContext.UNKNOWN else deviceContextOf(props)
    val reliable = reportedSdk != null && known(props["ro.product.manufacturer"]) &&
        known(props["ro.product.brand"]) && known(props["ro.product.device"]) &&
        known(brand) && known(manufacturer) && known(device)
    val complete = reliable && context.rom.lowercase() !in setOf("stock", "unknown", "other", "") && context.romVersion > 0
    DeviceProfile(
        brand = brand,
        model = Build.MODEL,
        device = device,
        sdk = Build.VERSION.SDK_INT,
        release = Build.VERSION.RELEASE,
        rom = if (complete) context.rom else "unknown",
        romVersion = if (complete) context.romVersion else 0,
        fingerprint = Build.FINGERPRINT,
        marketName = marketNameOf(props),
        romBuild = if (complete) romBuildOf(props) else "",
        manufacturer = manufacturer,
        litePropertiesReliable = reliable,
    )
}
