package io.github.samolego.canta.ui.viewmodel

import io.github.samolego.canta.generated.resources.*

import io.github.samolego.canta.generated.resources.lite_batch_blocked

import io.github.samolego.canta.data.app.AppBadgeInfo

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.samolego.canta.CANTA_PACKAGE_NAME
import io.github.samolego.canta.core.CantaDevice
import io.github.samolego.canta.core.CantaHandler
import io.github.samolego.canta.core.CantaPlatform
import io.github.samolego.canta.core.DeviceDiscovery
import io.github.samolego.canta.data.CantaSettings
import io.github.samolego.canta.generated.resources.Res
import io.github.samolego.canta.generated.resources.auth_required
import io.github.samolego.canta.generated.resources.auth_required_description
import io.github.samolego.canta.generated.resources.cannot_uninstall_canta
import io.github.samolego.canta.generated.resources.device_unreachable
import io.github.samolego.canta.ui.AppsType
import io.github.samolego.canta.ui.dialog.message
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString

/** The dialog the main screen is showing; at most one at a time. */
sealed interface MainDialog {
    data class ConfirmUninstall(val appCount: Int, val canResetToFactory: Boolean) : MainDialog
    data class Success(val count: Int, val isReinstall: Boolean) : MainDialog
    data class OperationIncomplete(val succeeded: Int, val unconfirmedPackages: List<String>, val isReinstall: Boolean, val reason: String? = null) : MainDialog
    data object ShizukuSetup : MainDialog
    data object ExplainBadges : MainDialog
    data class DeviceChooser(val devices: List<CantaDevice> = emptyList(), val isLoading: Boolean = false) : MainDialog
}

/**
 * Drives the main screen's flows: connecting to a device and the
 * authorize → confirm → authenticate → uninstall/reinstall sequence, exposing
 * the current step as [dialog].
 */
class MainViewModel(
    private val handler: CantaHandler,
    private val platform: CantaPlatform,
    private val settings: CantaSettings,
    private val appList: AppListViewModel,
) : ViewModel() {

    var dialog by mutableStateOf<MainDialog?>(null)
        private set

    /** What to do once the pending connection/authorization succeeds. */
    private var afterConnect: (suspend () -> Unit)? = null

    private data class Request(val serial: Long, val type: AppsType, val packages: List<String>, val user: Int?)
    private var sequence = 0L
    private var pendingConfirmation: Request? = null

    private fun current(request: Request): Boolean = request.serial == sequence &&
        appList.canAct(request.type) && request.user == handler.selectedUserId &&
        appList.selectedApps.toSet() == request.packages.toSet()

    init {
        if (handler.requiresDeviceSelection && !handler.isAuthorized) {
            openDeviceChooser { appList.loadApps() }
        } else {
            appList.loadApps()
        }
    }

    fun dismissDialog() {
        dialog = null
        afterConnect = null
        pendingConfirmation = null
    }

    fun showBadgesExplanation() {
        dialog = MainDialog.ExplainBadges
    }

    /** The FAB: uninstall ([AppsType.INSTALLED]) or reinstall the selected apps. */
    fun applyToSelected(type: AppsType) {
        if (!appList.canAct(type) || dialog != null || appList.selectedApps.isEmpty()) return
        val request = Request(++sequence, type, appList.selectedApps.toList(), handler.selectedUserId)
        viewModelScope.launch {
            if (CANTA_PACKAGE_NAME in request.packages) {
                platform.showMessage(getString(Res.string.cannot_uninstall_canta))
                return@launch
            }
            whenAuthorized { confirm(request) }
        }
    }

    fun requestSafetyAuthorization() {
        if (dialog != null || appList.isOperating || appList.isChangingUser) return
        viewModelScope.launch {
            whenAuthorized { appList.loadApps(force = true) }
        }
    }

    private suspend fun whenAuthorized(action: suspend () -> Unit) {
        when {
            handler.isAuthorized -> action()
            handler.requiresDeviceSelection -> openDeviceChooser(action)
            else -> {
                afterConnect = action
                dialog = MainDialog.ShizukuSetup
            }
        }
    }

    /** [MainDialog.ShizukuSetup] closed; [proceed] requests the Shizuku permission. */
    fun onShizukuSetupClosed(proceed: Boolean) {
        val action = afterConnect
        dismissDialog()
        if (!proceed || action == null) return
        viewModelScope.launch {
            handler.requestAuthorization()
            if (handler.isAuthorized) action() else platform.showMessage(getString(Res.string.device_unreachable))
        }
    }

    private suspend fun confirm(request: Request) {
        if (!current(request)) return
        val type = request.type
        val needsExtraConfirmation = appList.apps.any { app ->
            app.packageName in request.packages && (app.badgeInfo == AppBadgeInfo.UNSAFE || (app.isSystemApp && app.badgeInfo == null))
        }
        if (type == AppsType.INSTALLED && (settings.confirmBeforeUninstallFlow.first() || needsExtraConfirmation)) {
            val canReset = request.packages.any { handler.canResetToFactory(it) }
            if (!current(request)) return
            pendingConfirmation = request
            dialog = MainDialog.ConfirmUninstall(request.packages.size, canReset)
        } else {
            authenticateAndApply(request, resetToFactory = false)
        }
    }

    fun onUninstallConfirmed(resetToFactory: Boolean) {
        val request = pendingConfirmation ?: return
        pendingConfirmation = null
        dialog = null
        viewModelScope.launch { authenticateAndApply(request, resetToFactory) }
    }

    private suspend fun authenticateAndApply(request: Request, resetToFactory: Boolean) {
        if (!current(request)) return
        if (settings.authEnabledFlow.first()) {
            platform.requireBiometric(
                title = getString(Res.string.auth_required),
                subtitle = getString(Res.string.auth_required_description),
            ) { viewModelScope.launch { apply(request, resetToFactory) } }
        } else {
            apply(request, resetToFactory)
        }
    }

    private suspend fun apply(request: Request, resetToFactory: Boolean) {
        val allowUnsafe = settings.allowUnsafeUninstallsFlow.first()
        if (!current(request)) return
        sequence++ // Consume the request before suspending; duplicate callbacks cannot replay it.
        val summary = appList.applyToSelected(request.type, resetToFactory, request.packages, request.user, allowUnsafe)
        val isReinstall = request.type == AppsType.UNINSTALLED
        val reason = summary.stopReason?.let { stop ->
            getString(when (stop) {
                AppOperationStopReason.PROTECTED -> Res.string.lite_stop_protected
                AppOperationStopReason.CONNECTION_CHANGED -> Res.string.lite_stop_connection
                AppOperationStopReason.SAFETY_CHECK_FAILED -> Res.string.lite_stop_safety
                AppOperationStopReason.INTERRUPTED -> Res.string.lite_stop_interrupted
            })
        }
        when {
            summary.blocked -> platform.showMessage(reason ?: getString(Res.string.lite_batch_blocked))
            summary.unconfirmedPackages.isNotEmpty() -> {
                dialog = MainDialog.OperationIncomplete(
                    succeeded = summary.succeeded,
                    unconfirmedPackages = summary.unconfirmedPackages,
                    isReinstall = isReinstall,
                    reason = reason,
                )
            }
            summary.succeeded > 0 && !settings.hideSuccessDialogFlow.first() -> {
                dialog = MainDialog.Success(count = summary.succeeded, isReinstall = isReinstall)
            }
        }
    }

    // Device selection (desktop, web).

    private fun openDeviceChooser(then: suspend () -> Unit) {
        afterConnect = then
        dialog = MainDialog.DeviceChooser()
        if (handler.deviceDiscovery == DeviceDiscovery.List) refreshDevices()
    }

    fun refreshDevices() {
        viewModelScope.launch {
            updateChooser { copy(isLoading = true) }
            val devices = handler.availableDevices()
            updateChooser { copy(devices = devices, isLoading = false) }
        }
    }

    fun selectDevice(device: CantaDevice) = connect {
        handler.selectDevice(device)
        handler.isAuthorized
    }

    fun pickSystemDevice() = connect { handler.pickSystemDevice() != null }

    private fun connect(attempt: suspend () -> Boolean) {
        viewModelScope.launch {
            updateChooser { copy(isLoading = true) }
            if (attempt()) {
                val action = afterConnect
                dismissDialog()
                action?.invoke()
            } else {
                updateChooser { copy(isLoading = false) }
                handler.lastConnectionFailure?.let { platform.showMessage(it.message()) }
                if (handler.deviceDiscovery == DeviceDiscovery.List) refreshDevices()
            }
        }
    }

    private fun updateChooser(update: MainDialog.DeviceChooser.() -> MainDialog.DeviceChooser) {
        (dialog as? MainDialog.DeviceChooser)?.let { dialog = it.update() }
    }
}
