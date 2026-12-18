package io.github.samolego.canta.ui.screen

import kotlin.time.TimeSource

import kotlinx.coroutines.delay

import androidx.compose.runtime.setValue

import androidx.compose.runtime.mutableStateOf

import androidx.compose.runtime.remember

import androidx.compose.runtime.LaunchedEffect

import androidx.compose.material3.FloatingActionButtonDefaults

import androidx.compose.animation.slideOutVertically

import androidx.compose.animation.slideInVertically

import io.github.samolego.canta.ui.theme.LiteSpacing

import io.github.samolego.canta.ui.theme.LiteShapes

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import io.github.samolego.canta.generated.resources.lite_nav_apps
import io.github.samolego.canta.generated.resources.lite_nav_restore
import io.github.samolego.canta.generated.resources.settings
import io.github.samolego.canta.ui.navigation.Screen
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.samolego.canta.core.CantaHandler
import io.github.samolego.canta.core.CantaPlatform
import io.github.samolego.canta.data.app.Filter
import io.github.samolego.canta.generated.resources.Res
import io.github.samolego.canta.generated.resources.reinstall
import io.github.samolego.canta.generated.resources.uninstall
import io.github.samolego.canta.ui.AppsType
import io.github.samolego.canta.ui.component.AppList
import io.github.samolego.canta.ui.component.CantaTopBar
import io.github.samolego.canta.ui.component.fab.PresetEditFAB
import io.github.samolego.canta.ui.dialog.DeviceChooserDialog
import io.github.samolego.canta.ui.dialog.ExplainBadgesDialog
import io.github.samolego.canta.ui.dialog.NoWarrantyDialog
import io.github.samolego.canta.ui.dialog.OperationIncompleteDialog
import io.github.samolego.canta.ui.dialog.ShizukuRequirementDialog
import io.github.samolego.canta.ui.dialog.SuccessDialog
import io.github.samolego.canta.ui.dialog.UninstallAppsDialog
import io.github.samolego.canta.ui.viewmodel.AppListViewModel
import io.github.samolego.canta.ui.viewmodel.MainDialog
import io.github.samolego.canta.ui.viewmodel.MainViewModel
import io.github.samolego.canta.ui.viewmodel.SettingsViewModel
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** The app list screen: installed/uninstalled tabs, the action FAB and its dialogs. */
@Composable
fun MainScreen(
    handler: CantaHandler,
    platform: CantaPlatform,
    selectedAppsType: AppsType,
    mainViewModel: MainViewModel,
    appListViewModel: AppListViewModel,
    settingsViewModel: SettingsViewModel,
    presetEditMode: Boolean,
    onPresetEditFinish: () -> Unit,
    navigateToPage: (route: String) -> Unit,
    closeApp: () -> Unit,
    enableSelectAll: Boolean,
) {
    Scaffold(
        topBar = {
            CantaTopBar(
                openBadgesInfoDialog = mainViewModel::showBadgesExplanation,
                navigateToPage = navigateToPage,
                appListViewModel = appListViewModel,
                isRestore = selectedAppsType == AppsType.UNINSTALLED,
            )
        },
        floatingActionButton = {
            MainFab(
                visible = appListViewModel.selectedApps.isNotEmpty() && appListViewModel.canAct(selectedAppsType),
                presetEditMode = presetEditMode,
                appsType = selectedAppsType,
                onPresetEditFinish = onPresetEditFinish,
                onClick = { mainViewModel.applyToSelected(selectedAppsType) },
            )
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            val dataRefreshing = appListViewModel.isLoading || appListViewModel.isLoadingBadges
            var refreshVisible by remember(appListViewModel) { mutableStateOf(dataRefreshing) }
            var refreshStarted by remember(appListViewModel) { mutableStateOf(TimeSource.Monotonic.markNow()) }
            LaunchedEffect(dataRefreshing, refreshVisible) {
                if (dataRefreshing) {
                    if (!refreshVisible) {
                        refreshStarted = TimeSource.Monotonic.markNow()
                        refreshVisible = true
                    }
                } else if (refreshVisible) {
                    // Give the stock indicator time to settle after even a very fast load.
                    val remaining = 500L - refreshStarted.elapsedNow().inWholeMilliseconds
                    if (remaining > 0L) delay(remaining)
                    // A new load may have begun before the effect's cancellation is delivered.
                    if (!appListViewModel.isLoading && !appListViewModel.isLoadingBadges) {
                        refreshVisible = false
                    }
                }
            }
            PullToRefreshBox(
                isRefreshing = refreshVisible,
                onRefresh = {
                    if (!refreshVisible && !appListViewModel.isLoading && !appListViewModel.isLoadingBadges &&
                        !appListViewModel.isOperating && !appListViewModel.isChangingUser) {
                        // Publish the visual state at release, even if a warm load finishes
                        // before the next composition. The ViewModel still owns actual readiness.
                        refreshStarted = TimeSource.Monotonic.markNow()
                        refreshVisible = true
                        appListViewModel.loadApps()
                    }
                },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                AppList(
                    appType = selectedAppsType,
                    appListModel = appListViewModel,
                    settingsViewModel = settingsViewModel,
                    platform = platform,
                    handler = handler,
                    enableSelectAll = enableSelectAll,
                    onRequestAuthorization = mainViewModel::requestSafetyAuthorization,
                )
            }
        }
    }

    MainDialogs(handler, platform, mainViewModel, settingsViewModel, closeApp)
}

@Composable
private fun MainFab(
    visible: Boolean,
    presetEditMode: Boolean,
    appsType: AppsType,
    onPresetEditFinish: () -> Unit,
    onClick: () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(120)) + slideInVertically(
            animationSpec = tween(180, easing = FastOutSlowInEasing),
            initialOffsetY = { it / 5 },
        ),
        exit = fadeOut(animationSpec = tween(120)) + slideOutVertically(
            animationSpec = tween(140, easing = FastOutSlowInEasing),
            targetOffsetY = { it / 5 },
        ),
        label = "lite_action_fab",
    ) {
        if (presetEditMode) {
            PresetEditFAB(onPresetEditFinish = onPresetEditFinish)
            return@AnimatedVisibility
        }
        ExtendedFloatingActionButton(
            onClick = { if (visible) onClick() },
            shape = LiteShapes.card,
            elevation = FloatingActionButtonDefaults.elevation(
                defaultElevation = 2.dp,
                pressedElevation = 4.dp,
            ),
            modifier = Modifier.padding(end = 4.dp, bottom = 4.dp),
            containerColor = if (appsType == AppsType.INSTALLED) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = if (appsType == AppsType.INSTALLED) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer,
            icon = { Icon(if (appsType == AppsType.INSTALLED) Icons.Default.Delete else Icons.Default.InstallMobile, contentDescription = null) },
            text = { Text(stringResource(if (appsType == AppsType.INSTALLED) Res.string.uninstall else Res.string.reinstall)) },
        )
    }
}

/** Renders [MainViewModel.dialog] (once, outside the pager) and the startup disclaimer. */
@Composable
private fun MainDialogs(
    handler: CantaHandler,
    platform: CantaPlatform,
    mainViewModel: MainViewModel,
    settingsViewModel: SettingsViewModel,
    closeApp: () -> Unit,
) {
    val showRiskDialog by settingsViewModel.showRiskDialog.collectAsStateWithLifecycle()

    if (showRiskDialog) {
        NoWarrantyDialog(onProceed = settingsViewModel::acceptRiskDialog, onCancel = closeApp)
    }

    when (val dialog = mainViewModel.dialog) {
        null -> {}
        is MainDialog.ConfirmUninstall -> UninstallAppsDialog(
            appCount = dialog.appCount,
            canResetToFactory = dialog.canResetToFactory,
            onDismiss = mainViewModel::dismissDialog,
            onAgree = mainViewModel::onUninstallConfirmed,
        )
        is MainDialog.Success -> SuccessDialog(
            platform = platform,
            count = dialog.count,
            isReinstall = dialog.isReinstall,
            onDismissRequest = mainViewModel::dismissDialog,
        )
        is MainDialog.OperationIncomplete -> OperationIncompleteDialog(
            succeeded = dialog.succeeded,
            unconfirmedPackages = dialog.unconfirmedPackages,
            isReinstall = dialog.isReinstall,
            reason = dialog.reason,
            onDismissRequest = mainViewModel::dismissDialog,
        )
        MainDialog.ShizukuSetup -> ShizukuRequirementDialog(
            onClose = mainViewModel::onShizukuSetupClosed,
            handler = handler,
            platform = platform,
        )
        MainDialog.ExplainBadges -> ExplainBadgesDialog(onDismissRequest = mainViewModel::dismissDialog)
        is MainDialog.DeviceChooser -> DeviceChooserDialog(
            devices = dialog.devices,
            isLoading = dialog.isLoading,
            discovery = handler.deviceDiscovery,
            connectionSupported = handler.connectionSupported,
            onRefresh = mainViewModel::refreshDevices,
            onSystemPick = mainViewModel::pickSystemDevice,
            onSelect = mainViewModel::selectDevice,
            onDismiss = mainViewModel::dismissDialog,
        )
    }
}
