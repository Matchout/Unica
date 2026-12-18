package io.github.samolego.canta.ui.component

import androidx.compose.runtime.structuralEqualityPolicy

import androidx.compose.foundation.layout.BoxWithConstraints

import androidx.compose.foundation.verticalScroll

import androidx.compose.foundation.rememberScrollState

import androidx.compose.ui.graphics.Color

import kotlinx.coroutines.flow.distinctUntilChanged

import androidx.compose.runtime.snapshotFlow

import androidx.compose.material3.HorizontalDivider

import androidx.compose.foundation.layout.widthIn

import androidx.compose.ui.graphics.RectangleShape

import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.compose.foundation.lazy.rememberLazyListState

import androidx.compose.foundation.lazy.itemsIndexed

import androidx.compose.runtime.LaunchedEffect

import androidx.compose.foundation.layout.heightIn

import io.github.samolego.canta.generated.resources.*

import io.github.samolego.canta.data.app.Filter

import androidx.compose.ui.text.style.TextAlign

import androidx.compose.ui.draw.clip

import androidx.compose.material3.TextButton

import androidx.compose.material3.Icon

import androidx.compose.material.icons.filled.Lock

import androidx.compose.material.icons.filled.Search

import androidx.compose.material.icons.filled.RestoreFromTrash

import androidx.compose.material.icons.filled.Apps

import androidx.compose.material.icons.Icons

import androidx.compose.foundation.shape.CircleShape

import androidx.compose.foundation.background

import io.github.samolego.canta.ui.theme.LiteSpacing

import io.github.samolego.canta.ui.theme.LiteShapes

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import io.github.samolego.canta.generated.resources.lite_count
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.github.samolego.canta.data.app.AppBadgeInfo
import io.github.samolego.canta.data.app.AppInfo
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.unit.dp
import io.github.samolego.canta.generated.resources.Res
import io.github.samolego.canta.generated.resources.clear_selected_apps
import io.github.samolego.canta.generated.resources.loading_apps
import io.github.samolego.canta.generated.resources.loading_badges
import io.github.samolego.canta.generated.resources.no_apps_found
import io.github.samolego.canta.generated.resources.num_selected_apps
import io.github.samolego.canta.generated.resources.select_all
import io.github.samolego.canta.generated.resources.selected_apps
import io.github.samolego.canta.ui.AppsType
import io.github.samolego.canta.core.CantaHandler
import io.github.samolego.canta.core.CantaPlatform
import io.github.samolego.canta.ui.dialog.AppInfoDialog
import io.github.samolego.canta.ui.viewmodel.AppListViewModel
import io.github.samolego.canta.ui.viewmodel.SettingsViewModel

/** Space below the last row so the FAB never covers it. */
private val FAB_CLEARANCE = 84.dp

/** Narrowest app tile; wider windows get more columns. */
private val MIN_TILE_WIDTH = 360.dp

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppList(
    appType: AppsType = AppsType.INSTALLED,
    appListModel: AppListViewModel,
    settingsViewModel: SettingsViewModel,
    platform: CantaPlatform,
    handler: CantaHandler,
    enableSelectAll: Boolean = false,
    onRequestAuthorization: (() -> Unit)? = null,
) {
    var showAppDialog by remember { mutableStateOf<AppInfo?>(null) }
    var showSelectedReview by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    LaunchedEffect(listState, appListModel) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.mapNotNull { it.key as? String } }
            .distinctUntilChanged().collect { appListModel.updateIconPriority(it) }
    }

    val appList by remember { derivedStateOf { appListModel.appList.filter(appType::matches) } }
    val selectedAppList by remember { derivedStateOf { appListModel.selectedAppsSorted.filter(appType::matches) } }
    val allowUnsafeUninstalls by settingsViewModel.allowUnsafeUninstalls.collectAsStateWithLifecycle()
    LaunchedEffect(selectedAppList.isEmpty()) {
        if (selectedAppList.isEmpty()) showSelectedReview = false
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(),
    ) {
        if (showAppDialog != null) {
            AppInfoDialog(
                appInfo = appListModel.appWithIcon(showAppDialog!!),
                protectionMessage = appListModel.uninstallRestriction(showAppDialog!!, allowUnsafeUninstalls)?.let { stringResource(it) },
                platform = platform,
                handler = handler,
                onDismiss = { showAppDialog = null },
            )
        }

        if (appListModel.isLoading && appListModel.apps.isEmpty()) {
            LoadingAppsInfo()
        } else {
            if (appListModel.isLoadingBadges && !appListModel.isLoading && !appListModel.hasSafetySnapshot) {
                LoadingBadgesIndicator()
            } else if (appType == AppsType.INSTALLED && !appListModel.isLoading && !appListModel.isLoadingBadges && !appListModel.safetyReady && !appListModel.isOperating && !appListModel.isChangingUser) {
                Text(stringResource(when {
                    appListModel.roleAuthorizationRequired -> Res.string.lite_safety_auth_required
                    appListModel.roleProtectionUnavailable -> Res.string.lite_role_unavailable
                    else -> Res.string.lite_safety_unavailable
                }),
                    modifier = Modifier.padding(horizontal = LiteSpacing.page, vertical = 4.dp),
                    color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                if (appListModel.roleAuthorizationRequired && onRequestAuthorization != null) {
                    TextButton(onClick = onRequestAuthorization, modifier = Modifier.padding(horizontal = LiteSpacing.page)) {
                        Text(stringResource(Res.string.lite_authorize))
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = LiteSpacing.touch)
                    .padding(horizontal = LiteSpacing.page),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(Res.string.lite_count, appList.size),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.weight(1f),
                )
                if (selectedAppList.isNotEmpty()) {
                    TextButton(enabled = !appListModel.isOperating, onClick = { showSelectedReview = true }) {
                        Text(pluralStringResource(Res.plurals.num_selected_apps,
                            selectedAppList.size, selectedAppList.size))
                    }
                }
            }
            if (appListModel.canAct(appType) && appList.isNotEmpty() && (appType == AppsType.UNINSTALLED ||
                enableSelectAll && appListModel.selectedFilter.badgeInfo == AppBadgeInfo.RECOMMENDED)
            ) {
                // Derived from the selection, and scoped to the visible apps, so it
                // stays in sync and never clears selections on the other tab.
                val visiblePackages = appList.filter { appListModel.canSelect(it, appType, allowUnsafeUninstalls) }.map { it.packageName }
                SelectAllOption(
                    checked = visiblePackages.isNotEmpty() &&
                            visiblePackages.all { it in appListModel.selectedApps },
                    indeterminate = visiblePackages.any { it in appListModel.selectedApps } &&
                            !visiblePackages.all { it in appListModel.selectedApps },
                    onCheckedChange = { selectAll ->
                        if (selectAll) {
                            appListModel.selectedApps.addAll(visiblePackages)
                        } else {
                            visiblePackages.forEach { appListModel.selectedApps.remove(it) }
                        }
                    }
                )
            }

            if (showSelectedReview && selectedAppList.isNotEmpty()) {
                CantaDialog(
                    onDismissRequest = { showSelectedReview = false },
                    widthFraction = WIDE_DIALOG_WIDTH,
                    title = pluralStringResource(Res.plurals.num_selected_apps,
                        selectedAppList.size, selectedAppList.size),
                    buttons = {
                        TextButton(onClick = { showSelectedReview = false }) {
                            Text(stringResource(Res.string.ok))
                        }
                    },
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(LiteSpacing.gap),
                    ) {
                        item {
                            TextButton(onClick = {
                                selectedAppList.forEach { appListModel.selectedApps.remove(it.packageName) }
                                showSelectedReview = false
                            }) {
                                Text(pluralStringResource(Res.plurals.clear_selected_apps,
                                    selectedAppList.size, selectedAppList.size))
                            }
                        }
                        items(selectedAppList, key = { it.packageName }) { appInfo ->
                            SelectedAppTile(
                                appInfo = appListModel.appWithIcon(appInfo),
                                onCheckChanged = {
                                    appListModel.selectedApps.remove(appInfo.packageName)
                                },
                                onShowDialog = {
                                    showSelectedReview = false
                                    showAppDialog = appInfo
                                },
                            )
                        }
                    }
                }
            }

            if (appList.isNotEmpty()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.align(Alignment.CenterHorizontally).widthIn(max = 720.dp).fillMaxWidth().fillMaxHeight(),
                    contentPadding = PaddingValues(start = LiteSpacing.page, end = LiteSpacing.page, top = 4.dp, bottom = FAB_CLEARANCE + LiteSpacing.gap),
                ) {
                    itemsIndexed(appList, key = { _, app -> app.packageName }) { index, appInfo ->
                        val first = index == 0
                        val last = index == appList.lastIndex
                        val previousPackage = appList.getOrNull(index - 1)?.packageName
                        val nextPackage = appList.getOrNull(index + 1)?.packageName
                        val selection by remember(appListModel, appInfo.packageName, previousPackage, nextPackage) {
                            derivedStateOf(structuralEqualityPolicy()) {
                                val selected = appInfo.packageName in appListModel.selectedApps
                                Triple(selected,
                                    selected && previousPackage != null && previousPackage in appListModel.selectedApps,
                                    selected && nextPackage != null && nextPackage in appListModel.selectedApps)
                            }
                        }
                        val (selected, joinsPrevious, joinsNext) = selection
                        val selectionShape = if (!selected) LiteShapes.card else when {
                            joinsPrevious && joinsNext -> RectangleShape
                            joinsPrevious -> LiteShapes.selectionBottom
                            joinsNext -> LiteShapes.selectionTop
                            else -> LiteShapes.icon
                        }
                        val colors = MaterialTheme.colorScheme
                        val selectionColor = colors.primaryContainer.copy(alpha = 0.65f)
                        val shape = when {
                            first && last -> LiteShapes.card
                            first -> LiteShapes.cardTop
                            last -> LiteShapes.cardBottom
                            else -> RectangleShape
                        }
                        Column {
                            AppTile(
                                modifier = Modifier.fillMaxWidth(),
                                appInfo = appListModel.appWithIcon(appInfo),
                                groupShape = shape,
                                selectionShape = selectionShape,
                                checkedBackgroundColor = selectionColor,
                                isSelected = selected,
                                enabled = appListModel.canSelect(appInfo, appType, allowUnsafeUninstalls),
                                onCheckChanged = { checked ->
                                    if (checked && appListModel.canSelect(appInfo, appType, allowUnsafeUninstalls)) {
                                        appListModel.selectedApps.add(appInfo.packageName)
                                    } else if (!checked) {
                                        appListModel.selectedApps.remove(appInfo.packageName)
                                    }
                                },
                                onShowDialog = { showAppDialog = appInfo },
                            )
                            if (!last) {
                                HorizontalDivider(
                                    modifier = Modifier.fillMaxWidth()
                                        .background(colors.surface)
                                        .background(if (joinsNext) selectionColor else Color.Transparent)
                                        .padding(start = 70.dp, end = 12.dp),
                                    color = colors.outlineVariant.copy(alpha = 0.55f),
                                )
                            }
                        }
                    }
                }
            } else {
                LiteEmptyApps(appType, appListModel, handler)
            }
        }
    }
}

@Composable
fun LoadingBadgesIndicator() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(32.dp),
        )
        Spacer(modifier = Modifier.size(8.dp))
        Text(stringResource(Res.string.loading_badges))
    }
}

@Composable
fun SelectAllOption(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    indeterminate: Boolean = false,
) {
    CheckboxRow(
        checked = checked,
        onCheckedChange = onCheckedChange,
        label = stringResource(Res.string.select_all),
        // Same end inset as the app tiles' list items, so the checkboxes line up.
        modifier = Modifier.padding(start = LiteSpacing.page + LiteSpacing.card, end = LiteSpacing.page + 4.dp),
        textStyle = MaterialTheme.typography.bodyMedium,
        indeterminate = indeterminate,
    )
}

@Composable
fun LoadingAppsInfo() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(), contentAlignment = Alignment.Center
    ) {
        Column {
            CircularProgressIndicator(
                modifier = Modifier
                    .size(48.dp)
                    .align(Alignment.CenterHorizontally),
            )
            Spacer(modifier = Modifier.size(16.dp))
            Text(stringResource(Res.string.loading_apps))
        }
    }
}


@Composable
private fun LiteEmptyApps(appType: AppsType, model: AppListViewModel, handler: CantaHandler) {
    val restore = appType == AppsType.UNINSTALLED
    val searching = model.searchQuery.isNotBlank()
    val available = model.apps.filter(appType::matches)
    val riskFiltered = model.selectedFilter != Filter.any && available.any { it.isSystemApp || !model.onlySystem }
    val systemFiltered = model.onlySystem && available.isNotEmpty() && available.none { it.isSystemApp }
    val filtered = riskFiltered || systemFiltered
    val needsAuth = !handler.isAuthorized && (restore || model.apps.isEmpty())
    val title = when {
        searching -> Res.string.lite_empty_search
        filtered -> Res.string.lite_empty_filter
        needsAuth -> Res.string.lite_empty_auth
        restore -> Res.string.lite_empty_restore
        else -> Res.string.no_apps_found
    }
    val subtitle = when {
        searching -> Res.string.lite_empty_search_desc
        systemFiltered -> Res.string.lite_empty_system_desc
        filtered -> Res.string.lite_empty_filter_desc
        needsAuth -> Res.string.lite_empty_auth_desc
        restore -> Res.string.lite_empty_restore_desc
        else -> Res.string.lite_empty_apps_desc
    }
    val icon = when {
        searching || filtered -> Icons.Default.Search
        needsAuth -> Icons.Default.Lock
        restore -> Icons.Default.RestoreFromTrash
        else -> Icons.Default.Apps
    }
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val viewportHeight = maxHeight
        Box(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = viewportHeight)
            .padding(horizontal = 32.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(LiteSpacing.gap)) {
            Box(Modifier.size(72.dp).clip(CircleShape).background(colors.surfaceVariant), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(32.dp))
            }
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium, color = colors.onSurface, textAlign = TextAlign.Center)
            Text(stringResource(subtitle), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
            val ready = !model.isLoading && !model.isLoadingBadges && !model.isOperating && !model.isChangingUser
            if (searching || filtered) {
                TextButton(enabled = ready, onClick = {
                    when {
                        searching -> model.searchQuery = ""
                        systemFiltered -> model.onlySystem = false
                        riskFiltered -> model.selectedFilter = Filter.any
                    }
                }) {
                    Text(stringResource(when {
                        searching -> Res.string.clear_search
                        systemFiltered -> Res.string.lite_show_all_apps
                        else -> Res.string.lite_clear_risk_filter
                    }))
                }
            }
            TextButton(enabled = ready, onClick = { model.loadApps() }) {
                Text(stringResource(Res.string.lite_refresh_apps))
            }
        }
        }
    }
}
