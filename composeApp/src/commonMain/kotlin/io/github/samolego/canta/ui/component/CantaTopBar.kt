package io.github.samolego.canta.ui.component

import io.github.samolego.canta.data.app.Filter

import io.github.samolego.canta.ui.theme.LiteSpacing

import io.github.samolego.canta.ui.theme.LiteShapes

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.samolego.canta.APP_NAME
import io.github.samolego.canta.generated.resources.*
import io.github.samolego.canta.ui.menu.FiltersMenu
import io.github.samolego.canta.ui.menu.MoreOptionsMenu
import io.github.samolego.canta.ui.viewmodel.AppListViewModel
import org.jetbrains.compose.resources.stringResource

@Composable
fun CantaTopBar(
    openBadgesInfoDialog: () -> Unit,
    navigateToPage: (route: String) -> Unit,
    appListViewModel: AppListViewModel,
    isRestore: Boolean = false,
) {
    var showFilters by remember { mutableStateOf(false) }
    var showMore by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.background) {
        Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = LiteSpacing.page, vertical = 6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(if (isRestore) Res.string.lite_nav_restore else Res.string.lite_nav_apps),
                        fontSize = 25.sp, fontWeight = FontWeight.SemiBold,
                        color = colors.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Box {
                    IconButton(onClick = { showFilters = true; focus.clearFocus() }) {
                        Icon(Icons.Default.FilterAlt, stringResource(Res.string.filter),
                            tint = if (appListViewModel.selectedFilter != Filter.any || !appListViewModel.onlySystem) colors.primary else colors.onSurfaceVariant)
                    }
                    FiltersMenu(showMenu = showFilters, onDismiss = { showFilters = false }, appListViewModel = appListViewModel)
                }
                Box {
                    IconButton(onClick = { showMore = true; focus.clearFocus() }) {
                        Icon(Icons.Default.MoreVert, stringResource(Res.string.more_options))
                    }
                    MoreOptionsMenu(showMenu = showMore, onDismiss = { showMore = false },
                        showBadgeInfoDialog = openBadgesInfoDialog, navigateToPage = navigateToPage)
                }
            }
            Spacer(Modifier.height(LiteSpacing.gap))
            TextField(
                value = appListViewModel.searchQuery,
                onValueChange = { appListViewModel.searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = LiteShapes.pill,
                textStyle = MaterialTheme.typography.bodyMedium,
                placeholder = { Text(stringResource(if (isRestore) Res.string.lite_search_restore else Res.string.search_apps)) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = colors.onSurfaceVariant) },
                trailingIcon = {
                    if (appListViewModel.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { appListViewModel.searchQuery = "" }) {
                            Icon(Icons.Default.Clear, stringResource(Res.string.clear_search))
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = colors.surfaceContainerHigh,
                    unfocusedContainerColor = colors.surfaceContainerHigh,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                    errorIndicatorColor = Color.Transparent,
                ),
            )
        }
    }
}
