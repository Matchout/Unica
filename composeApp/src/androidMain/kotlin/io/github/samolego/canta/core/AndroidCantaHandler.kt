package io.github.samolego.canta.core

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import io.github.samolego.canta.core.shizuku.ShizukuPermission
import io.github.samolego.canta.core.shizuku.ShizukuServices
import io.github.samolego.canta.data.app.AppInfo
import io.github.samolego.canta.packages.OperationResult
import io.github.samolego.canta.packages.PackageDetails
import io.github.samolego.canta.packages.PackageOperations
import io.github.samolego.canta.packages.canResetToFactory
import io.github.samolego.canta.packages.getAllPackages
import io.github.samolego.canta.packages.getInfoForPackage
import io.github.samolego.canta.packages.inDisplayOrder
import io.github.samolego.canta.packages.loadIconBitmap
import io.github.samolego.canta.packages.readSafely
import io.github.samolego.canta.packages.toPackageDetails
import io.github.samolego.canta.ui.component.APP_ICON_SIZE
import io.github.samolego.canta.util.LogUtils
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Android [CantaHandler]: reads packages in-process and changes them through
 * Shizuku, with the same [PackageOperations] the ADB helper uses.
 */
class AndroidCantaHandler(
    private val context: Context,
) : CantaHandler {

    private companion object {
        const val TAG = "AndroidCantaHandler"
    }

    private val packageManager: PackageManager get() = context.packageManager

    private val operations by lazy { PackageOperations(ShizukuServices, context) }

    /**
     * Runs the hundreds of package reads and icon renders. Not
     * [Dispatchers.Default]: Compose resources load there while the main
     * thread waits for them (`runBlocking` in `stringResource`), so a queue of
     * our work on it would freeze the UI until the queue drains.
     */
    private val packageDispatcher = Dispatchers.IO.limitedParallelism(Runtime.getRuntime().availableProcessors().coerceIn(2, 4))
    private val iconDispatcher = Dispatchers.IO.limitedParallelism(2)

    private val iconSizePx: Int
        get() = (APP_ICON_SIZE.value * context.resources.displayMetrics.density).roundToInt()

    /** The packages from the last [loadApps], whose icons [loadIcons] renders. */
    @Volatile
    private var packages: List<Pair<PackageDetails, ApplicationInfo?>> = emptyList()
    private data class IconSnapshot(val byPackage: Map<String, ApplicationInfo?>, val displayOrder: List<String>)
    @Volatile
    private var iconSnapshot = IconSnapshot(emptyMap(), emptyList())

    override val isAuthorized: Boolean
        get() = ShizukuPermission.isCantaAuthorized()

    override val privilegeStatus: PrivilegeStatus
        get() = ShizukuPermission.privilegeStatus(packageManager)

    override suspend fun loadApps(): List<AppInfo> = readApps(updateIcons = true)
    override suspend fun loadAppsForPreflight(): List<AppInfo> = readApps(updateIcons = false)

    private suspend fun readApps(updateIcons: Boolean): List<AppInfo> = withContext(packageDispatcher) {
        // Reading labels loads each app's resources, which is slow on a cold
        // start; read packages in parallel, like the ADB helper does.
        val local = packageManager.getAllPackages()
        val privileged = if (isAuthorized) operations.privilegedInstalledPackages() else emptyList()
        val all = (privileged + local).distinctBy { it.packageName }
        packages = all
            .map { info -> async { readSafely(info) { info.toPackageDetails(packageManager) to info.applicationInfo } } }
            .awaitAll()
            .filterNotNull()
        if (updateIcons) iconSnapshot = IconSnapshot(
            packages.associate { (details, appInfo) -> details.packageName to appInfo },
            packages.map { it.first }.inDisplayOrder().map { it.packageName },
        )
        packages.map { (details, _) -> AppInfo(details) }
    }

    /**
     * Renders icons in parallel but emits them in display order, so the list
     * fills in top-down while the rest are still rendering.
     */
    override fun loadIcons(): Flow<Pair<String, ImageBitmap>> = loadIconsFor(null)
    override fun loadIcons(packageNames: Set<String>): Flow<Pair<String, ImageBitmap>> = loadIconsFor(packageNames)

    private fun loadIconsFor(requested: Set<String>?): Flow<Pair<String, ImageBitmap>> = flow {
        val snapshot = iconSnapshot
        val sizePx = iconSizePx
        val ordered = requested?.toList() ?: snapshot.displayOrder
        coroutineScope {
            for (batch in ordered.chunked(8)) {
                val jobs = batch.map { pkg ->
                    async(iconDispatcher) {
                        snapshot.byPackage[pkg]?.let { packageManager.loadIconBitmap(it, sizePx) }
                            ?.let { pkg to it.asImageBitmap() }
                    }
                }
                jobs.forEach { job -> job.await()?.let { emit(it) } }
            }
        }
    }

    override suspend fun dynamicProtectedPackages(): Set<String> = withContext(packageDispatcher) {
        check(isAuthorized) { "Shizuku authorization required for role protection" }
        check(ShizukuServices.userId == android.os.Process.myUserHandle().hashCode()) { "Wrong user for role protection" }
        buildSet {
            val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val privilegedHome = operations.privilegedRoleCandidates(home, flags = PackageManager.MATCH_DEFAULT_ONLY)
            check(privilegedHome.isNotEmpty()) { "No verified Home candidate" }
            addAll(privilegedHome)
            packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName?.let { add(it) }
            packageManager.queryIntentActivities(home, PackageManager.MATCH_DEFAULT_ONLY).forEach { add(it.activityInfo.packageName) }
            val ime = android.provider.Settings.Secure.getString(context.contentResolver, android.provider.Settings.Secure.DEFAULT_INPUT_METHOD)
            if (!ime.isNullOrBlank()) {
                add(checkNotNull(android.content.ComponentName.unflattenFromString(ime)) { "Cannot identify default input method" }.packageName)
            }
            val privilegedIme = operations.privilegedRoleCandidates(Intent("android.view.InputMethod"), service = true)
            check(privilegedIme.isNotEmpty()) { "No verified input method candidate" }
            addAll(privilegedIme)
            context.getSystemService(android.view.inputmethod.InputMethodManager::class.java)
                ?.enabledInputMethodList?.forEach { add(it.packageName) }
            val dial = Intent(Intent.ACTION_DIAL, android.net.Uri.parse("tel:0"))
            addAll(operations.privilegedRoleCandidates(dial))
            packageManager.queryIntentActivities(dial, 0).forEach { add(it.activityInfo.packageName) }
            context.getSystemService(android.telecom.TelecomManager::class.java)?.defaultDialerPackage
                ?.takeIf { it.isNotBlank() }?.let { add(it) }
            val sms = Intent(Intent.ACTION_SENDTO, android.net.Uri.parse("smsto:0"))
            addAll(operations.privilegedRoleCandidates(sms))
            packageManager.queryIntentActivities(sms, 0).forEach { add(it.activityInfo.packageName) }
            android.provider.Telephony.Sms.getDefaultSmsPackage(context)?.takeIf { it.isNotBlank() }?.let { add(it) }
            check(isAuthorized) { "Authorization changed during role query" }
        }
    }

    override suspend fun canResetToFactory(packageName: String): Boolean =
        packageManager.getInfoForPackage(packageName)?.applicationInfo?.canResetToFactory == true

    override fun uninstallApps(packageNames: List<String>, resetToFactory: Boolean): Flow<OperationResult> =
        flow { packageNames.forEach { emit(operations.uninstall(it, resetToFactory)) } }.flowOn(Dispatchers.IO)

    override fun reinstallApps(packageNames: List<String>): Flow<OperationResult> =
        flow { packageNames.forEach { emit(operations.reinstall(it)) } }.flowOn(Dispatchers.IO)

    override suspend fun requestAuthorization() {
        val deferred = CompletableDeferred<Boolean>()
        withContext(Dispatchers.Main) {
            ShizukuPermission.requestShizukuPermission { result ->
                deferred.complete(result == PackageManager.PERMISSION_GRANTED)
            }
        }
        deferred.await()
    }

    override suspend fun packageExists(packageName: String): Boolean =
        packageManager.getInfoForPackage(packageName) != null

    override suspend fun openAppDetails(packageName: String) {
        try {
            val uri = android.net.Uri.fromParts("package", packageName, null)
            val intent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            LogUtils.e(TAG, "Failed to open app details for '$packageName'", e)
        }
    }
}
