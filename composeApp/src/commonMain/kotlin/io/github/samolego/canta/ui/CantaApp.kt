package io.github.samolego.canta.ui

import androidx.compose.animation.ExitTransition

import androidx.compose.runtime.derivedStateOf

import androidx.compose.runtime.saveable.rememberSaveableStateHolder

import androidx.compose.runtime.saveable.rememberSaveable

import io.github.samolego.canta.ui.component.LiteBottomBar

import io.github.samolego.canta.data.app.Filter

import androidx.navigation.compose.currentBackStackEntryAsState

import androidx.compose.ui.draw.clipToBounds

import androidx.compose.foundation.layout.*

import io.github.samolego.canta.ui.theme.LiteSpacing

import io.github.samolego.canta.ui.theme.LiteShapes

import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraphBuilder
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import io.github.samolego.canta.core.CantaAppDependencies
import io.github.samolego.canta.core.DeviceUser
import io.github.samolego.canta.generated.resources.Res
import io.github.samolego.canta.generated.resources.preset_save_error
import io.github.samolego.canta.generated.resources.select_all_enabled
import io.github.samolego.canta.generated.resources.select_all_tip
import io.github.samolego.canta.ui.navigation.Screen
import io.github.samolego.canta.ui.screen.LogsScreen
import io.github.samolego.canta.ui.screen.MainScreen
import io.github.samolego.canta.ui.screen.PresetsScreen
import io.github.samolego.canta.ui.screen.SettingsScreen
import io.github.samolego.canta.ui.theme.CantaTheme
import io.github.samolego.canta.ui.viewmodel.AppListViewModel
import io.github.samolego.canta.ui.viewmodel.MainViewModel
import io.github.samolego.canta.ui.viewmodel.PresetsViewModel
import io.github.samolego.canta.ui.viewmodel.SettingsViewModel
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString

/** Taps on the version in settings that unlock "select all" for recommended apps. */
private const val SECRET_TAPS = 6

/** Taps after which the remaining count is hinted. */
private const val SECRET_TAPS_HINT_AFTER = 3

/** The app's root composable, shared by the Android, desktop and web entry points. */
@Composable
fun CantaApp(deps: CantaAppDependencies, closeApp: () -> Unit) {
    CantaApp(deps, permissionRefresh = 0, closeApp = closeApp)
}

@Composable
fun CantaApp(deps: CantaAppDependencies, permissionRefresh: Int, closeApp: () -> Unit) {
    CantaTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            CantaNavigation(deps, closeApp, permissionRefresh)
        }
    }
}

@Composable
private fun CantaNavigation(deps: CantaAppDependencies, closeApp: () -> Unit, permissionRefresh: Int) {
    val handler = deps.handler
    val platform = deps.platform

    val navController = rememberNavController()
    val coroutineScope = rememberCoroutineScope()

    val appListViewModel: AppListViewModel = viewModel { AppListViewModel(handler, deps.bloatRepository) }
    val settingsViewModel: SettingsViewModel = viewModel { SettingsViewModel(deps.settings) }
    val presetViewModel: PresetsViewModel = viewModel { PresetsViewModel(deps.presetStore, handler, platform) }
    val mainViewModel: MainViewModel = viewModel { MainViewModel(handler, platform, deps.settings, appListViewModel) }

    LaunchedEffect(permissionRefresh) {
        if (permissionRefresh != 0) appListViewModel.loadApps(force = true)
    }

    // Root tabs share one navigation destination; presets use the last list tab.
    var selectedRootTab by rememberSaveable { mutableIntStateOf(AppsType.INSTALLED.ordinal) }
    var lastListTab by rememberSaveable { mutableIntStateOf(AppsType.INSTALLED.ordinal) }
    val rootTabStates = rememberSaveableStateHolder()
    val selectedAppsType by remember { derivedStateOf { AppsType.entries[lastListTab] } }
    fun selectRootTab(index: Int) {
        if (index == selectedRootTab || appListViewModel.isOperating || appListViewModel.isChangingUser) return
        if (index in AppsType.entries.indices) {
            if (lastListTab != index) {
                appListViewModel.selectedFilter = Filter.any
                appListViewModel.searchQuery = ""
                appListViewModel.selectedApps.clear()
            }
            lastListTab = index
        }
        selectedRootTab = index
    }
    val currentEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentEntry?.destination?.route ?: Screen.Main.route
    val showRootTabs = currentRoute == Screen.Main.route

    var versionTapCounter by remember { mutableIntStateOf(0) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(platform) {
        platform.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = Screen.Main.route,
            modifier = Modifier.fillMaxSize().clipToBounds(),
            enterTransition = {
                slideInHorizontally(
                    animationSpec = tween(240, easing = FastOutSlowInEasing),
                    initialOffsetX = { it },
                )
            },
            exitTransition = { ExitTransition.None },
            popEnterTransition = { EnterTransition.None },
            popExitTransition = {
                slideOutHorizontally(
                    animationSpec = tween(240, easing = FastOutSlowInEasing),
                    targetOffsetX = { it },
                )
            },
            predictivePopEnterTransition = { _ -> EnterTransition.None },
            predictivePopExitTransition = { edge ->
                slideOutHorizontally(
                    animationSpec = tween(240, easing = LinearEasing),
                    targetOffsetX = { width -> if (edge == 0) width else -width },
                )
            },
        ) {
            litePage(Screen.Main.route) {
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        rootTabStates.SaveableStateProvider(selectedRootTab) {
                            if (selectedRootTab == 2) {
                                var deviceUsers by remember { mutableStateOf(emptyList<DeviceUser>()) }
                                var selectedUserId by remember { mutableStateOf(handler.selectedUserId) }
                                LaunchedEffect(Unit) {
                                    if (handler.isAuthorized) {
                                        deviceUsers = handler.availableUsers()
                                        selectedUserId = handler.selectedUserId
                                    }
                                }
                                SettingsScreen(
                                    platform = platform,
                                    onNavigateBack = { selectRootTab(lastListTab) },
                                    settingsViewModel = settingsViewModel,
                                    deviceUsers = deviceUsers,
                                    selectedUserId = selectedUserId,
                                    onUserSelected = { id ->
                                        coroutineScope.launch {
                                            appListViewModel.selectUser(id)
                                            selectedUserId = handler.selectedUserId
                                        }
                                    },
                                    onVersionTap = {
                                        versionTapCounter += 1
                                        coroutineScope.launch {
                                            when {
                                                versionTapCounter == SECRET_TAPS ->
                                                    platform.showMessage(getString(Res.string.select_all_enabled))
                                                versionTapCounter in (SECRET_TAPS_HINT_AFTER + 1)..<SECRET_TAPS ->
                                                    platform.showMessage(getString(Res.string.select_all_tip, SECRET_TAPS - versionTapCounter))
                                            }
                                        }
                                    },
                                )
                            } else {
                                MainScreen(
                                    handler = handler,
                                    platform = platform,
                                    selectedAppsType = selectedAppsType,
                                    mainViewModel = mainViewModel,
                                    appListViewModel = appListViewModel,
                                    settingsViewModel = settingsViewModel,
                                    presetEditMode = presetViewModel.editingPreset != null,
                                    onPresetEditFinish = {
                                        val preset = presetViewModel.editingPreset ?: return@MainScreen
                                        presetViewModel.setPresetApps(
                                            preset = preset,
                                            // Snapshot: the selection is cleared right after saving.
                                            newApps = appListViewModel.selectedApps.toSet(),
                                            onSuccess = {
                                                appListViewModel.selectedApps.clear()
                                                presetViewModel.editingPreset = null
                                                navController.navigate(Screen.Presets.route)
                                            },
                                            onError = {
                                                coroutineScope.launch { platform.showMessage(getString(Res.string.preset_save_error)) }
                                            },
                                        )
                                    },
                                    navigateToPage = { route ->
                                        if (!appListViewModel.isOperating && !appListViewModel.isChangingUser) {
                                            if (route == Screen.Settings.route) selectRootTab(2)
                                            else navController.navigate(route)
                                        }
                                    },
                                    closeApp = closeApp,
                                    enableSelectAll = versionTapCounter >= SECRET_TAPS,
                                )
                            }
                        }
                    }
                    LiteBottomBar(selected = selectedRootTab, onSelect = ::selectRootTab)
                }
            }
            litePage(Screen.Logs.route) {
                LogsScreen(
                    platform = platform,
                    onNavigateBack = { navController.navigateUp() },
                )
            }
            litePage(Screen.Presets.route) {
                PresetsScreen(
                    platform = platform,
                    presetViewModel = presetViewModel,
                    onNavigateBack = { appliedPreset ->
                        appliedPreset?.let { preset ->
                            // Select only preset apps shown on the current tab.
                            // Unknown packages can't match any tab, so they are
                            // dropped too: handlers couldn't act on them anyway.
                            val byPackage = appListViewModel.apps.associateBy { it.packageName }
                            appListViewModel.selectedApps.clear()
                            appListViewModel.selectedApps.addAll(
                                preset.apps.filter { pkg ->
                                    byPackage[pkg]?.let { selectedAppsType.matches(it) } == true
                                }
                            )
                        }
                        navController.navigateUp()
                    },
                    appListViewModel = appListViewModel,
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = if (showRootTabs) 76.dp else 0.dp).navigationBarsPadding(),
        )
    }
}


// Clip only the moving page; at rest it remains a normal edge-to-edge screen.
private fun NavGraphBuilder.litePage(route: String, content: @Composable () -> Unit) {
    composable(route = route) {
        val radius by transition.animateDp(
            transitionSpec = { tween(240, easing = LinearEasing) },
            label = "lite_page_corner",
        ) { state ->
            if (route == Screen.Main.route || state == EnterExitState.Visible) 0.dp else LiteShapes.dialogRadius
        }
        Box(
            modifier = Modifier.fillMaxSize()
                .graphicsLayer {
                    shape = RoundedCornerShape(radius)
                    clip = radius > 0.dp
                }
                .background(MaterialTheme.colorScheme.background),
        ) {
            content()
        }
    }
}
