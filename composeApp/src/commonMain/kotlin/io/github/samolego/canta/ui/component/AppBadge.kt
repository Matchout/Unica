package io.github.samolego.canta.ui.component

import io.github.samolego.canta.ui.theme.LiteSpacing

import io.github.samolego.canta.ui.theme.LiteShapes

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.samolego.canta.APP_NAME
import io.github.samolego.canta.data.app.AppBadgeInfo
import io.github.samolego.canta.generated.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
fun liteBadgeLabel(type: AppBadgeInfo): String = stringResource(when (type) {
    AppBadgeInfo.RECOMMENDED -> Res.string.lite_badge_recommended
    AppBadgeInfo.ADVANCED -> Res.string.lite_badge_advanced
    AppBadgeInfo.EXPERT -> Res.string.lite_badge_expert
    AppBadgeInfo.UNSAFE -> Res.string.lite_badge_unsafe
    AppBadgeInfo.SYSTEM -> Res.string.lite_badge_system
})

@Composable
fun liteBadgeExplanation(type: AppBadgeInfo): String = stringResource(when (type) {
    AppBadgeInfo.RECOMMENDED -> Res.string.lite_explain_recommended
    AppBadgeInfo.ADVANCED -> Res.string.lite_explain_advanced
    AppBadgeInfo.EXPERT -> Res.string.lite_explain_expert
    AppBadgeInfo.UNSAFE -> Res.string.lite_explain_unsafe
    AppBadgeInfo.SYSTEM -> Res.string.lite_explain_system
})

@Composable
fun AppBadge(type: AppBadgeInfo, compact: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    val (background, foreground) = when (type) {
        AppBadgeInfo.RECOMMENDED -> colors.tertiaryContainer to colors.onTertiaryContainer
        AppBadgeInfo.ADVANCED -> if (dark) Color(0xFF513B20) to Color(0xFFFFD18D) else Color(0xFFFFEFD5) to Color(0xFF8C5000)
        AppBadgeInfo.EXPERT -> if (dark) Color(0xFF59232D) to Color(0xFFFFB5C0) else Color(0xFFFFE4E6) to Color(0xFFB1243C)
        AppBadgeInfo.UNSAFE -> if (dark) Color(0xFF772B39) to Color(0xFFFFD9DE) else Color(0xFFB1243C) to Color.White
        AppBadgeInfo.SYSTEM -> colors.surfaceVariant to colors.onSurfaceVariant
    }
    LiteBadge(liteBadgeLabel(type), background, foreground, compact = compact)
}

@Composable
fun SystemBadge() = AppBadge(AppBadgeInfo.SYSTEM)

@Composable
fun LiteUserBadge() = LiteBadge(stringResource(Res.string.lite_badge_user),
    MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)

@Composable
fun DisabledBadge() = LiteBadge(stringResource(Res.string.badge_disabled),
    MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
fun CantaBadge() = LiteBadge(APP_NAME, MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)

@Composable
private fun LiteBadge(label: String, background: Color, foreground: Color, compact: Boolean = false) {
    Surface(shape = LiteShapes.tag, color = background, contentColor = foreground) {
        Text(label, modifier = Modifier.padding(horizontal = 7.dp, vertical = if (compact) 1.dp else 3.dp),
            style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Medium)
    }
}


@Composable
internal fun LiteInlineRisk(type: AppBadgeInfo) {
    if (type == AppBadgeInfo.UNSAFE) {
        AppBadge(type, compact = true)
        return
    }
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    val tint = when (type) {
        AppBadgeInfo.RECOMMENDED -> colors.tertiary
        AppBadgeInfo.ADVANCED -> if (dark) Color(0xFFFFD18D) else Color(0xFF8C5000)
        AppBadgeInfo.EXPERT -> if (dark) Color(0xFFFFB5C0) else Color(0xFFB1243C)
        AppBadgeInfo.SYSTEM -> colors.onSurfaceVariant
        AppBadgeInfo.UNSAFE -> colors.error
    }
    Text("• ${liteBadgeLabel(type)}", style = MaterialTheme.typography.labelSmall,
        color = tint, fontWeight = FontWeight.Medium)
}
