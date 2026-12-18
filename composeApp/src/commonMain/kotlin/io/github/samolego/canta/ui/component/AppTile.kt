package io.github.samolego.canta.ui.component

import io.github.samolego.canta.data.app.AppBadgeInfo

import io.github.samolego.canta.generated.resources.*

import androidx.compose.ui.graphics.Shape

import io.github.samolego.canta.ui.theme.LiteSpacing

import io.github.samolego.canta.ui.theme.LiteShapes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import io.github.samolego.canta.generated.resources.Res
import io.github.samolego.canta.generated.resources.lite_badge_user
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import io.github.samolego.canta.CANTA_PACKAGE_NAME
import io.github.samolego.canta.data.app.AppInfo

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppTile(
    modifier: Modifier = Modifier,
    appInfo: AppInfo,
    isSelected: Boolean,
    enabled: Boolean = true,
    onCheckChanged: (Boolean) -> Unit,
    onShowDialog: () -> Unit,
    showBorder: Boolean = false,
    checkedColor: Color = MaterialTheme.colorScheme.primary,
    checkedBackgroundColor: Color = MaterialTheme.colorScheme.primaryContainer.copy(
        alpha = 0.65f
    ),
    groupShape: Shape = LiteShapes.card,
    selectionShape: Shape = LiteShapes.card,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = groupShape,
        color = colors.surface,
    ) {
        Row(
            Modifier.fillMaxWidth().clip(selectionShape)
                .background(if (isSelected) checkedBackgroundColor else Color.Transparent)
                .liteClickable(onClick = onShowDialog)
                .padding(start = LiteSpacing.card, end = 4.dp, top = 9.dp, bottom = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AppIconImage(appInfo)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    val name = appInfo.name.ifBlank { appInfo.packageName }
                    Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium,
                        maxLines = if (name == appInfo.packageName) 2 else 1, overflow = TextOverflow.Ellipsis)
                    if (name != appInfo.packageName) {
                        Text(appInfo.packageName, style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        val risk = appInfo.badgeInfo?.takeUnless { it == AppBadgeInfo.SYSTEM && appInfo.isSystemApp }
                        risk?.let { LiteInlineRisk(it) }
                        val kind = stringResource(if (appInfo.isSystemApp) Res.string.lite_system_app else Res.string.lite_user_app)
                        Text(if (risk == null) kind else "· $kind", style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant)
                        if (appInfo.isDisabled) Text(stringResource(Res.string.badge_disabled),
                            style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                        if (appInfo.packageName == CANTA_PACKAGE_NAME) CantaBadge()
                    }
                }
            }
            Box(
                modifier = Modifier.size(LiteSpacing.touch).clip(CircleShape).liteToggleable(value = isSelected, enabled = enabled, round = true,
                    role = Role.Checkbox, onValueChange = onCheckChanged),
                contentAlignment = Alignment.Center,
            ) {
                LiteSelectionMark(
                    checked = isSelected,
                    enabled = enabled,
                    selectedColor = checkedColor,
                    checkColor = if (checkedColor == colors.error) colors.onError else colors.onPrimary,
                )
            }
        }
    }
}

@Composable
fun SelectedAppTile(
    modifier: Modifier = Modifier,
    appInfo: AppInfo,
    onCheckChanged: (Boolean) -> Unit,
    onShowDialog: () -> Unit,
) {
    AppTile(
        modifier = modifier,
        appInfo = appInfo,
        isSelected = true,
        showBorder = false,
        onCheckChanged = onCheckChanged,
        onShowDialog = onShowDialog,
        checkedColor = MaterialTheme.colorScheme.error,
        checkedBackgroundColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
    )
}

/** Size app icons are shown at; Android renders them at exactly this size. */
val APP_ICON_SIZE = 48.dp

@Composable
fun AppIconImage(
    appInfo: AppInfo,
) {
    AppIconImage(
        appIconImage = appInfo.icon,
        contentDescription = appInfo.name,
    )
}

@Composable
fun AppIconImage(
    appIconImage: ImageBitmap?,
    contentDescription: String,
) {
    if (appIconImage != null) {
        Image(
            bitmap = appIconImage,
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(APP_ICON_SIZE).clip(LiteShapes.icon)
        )
    } else {
        Box(
            Modifier.size(APP_ICON_SIZE).clip(LiteShapes.icon)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Default.Android, contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(25.dp))
        }
    }
}
