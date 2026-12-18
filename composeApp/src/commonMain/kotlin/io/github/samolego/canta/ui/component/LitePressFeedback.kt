package io.github.samolego.canta.ui.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import io.github.samolego.canta.ui.theme.LiteShapes
import io.github.samolego.canta.ui.theme.LiteSpacing

@Composable
private fun Modifier.litePressTint(source: InteractionSource, round: Boolean = false): Modifier {
    val pressed by source.collectIsPressedAsState()
    val focused by source.collectIsFocusedAsState()
    val opacity by animateFloatAsState(
        targetValue = when {
            pressed -> 0.06f
            focused -> 0.09f
            else -> 0f
        },
        animationSpec = tween(if (pressed || focused) 80 else 120),
        label = "lite_press_tint",
    )
    val ink = MaterialTheme.colorScheme.onSurface
    // Read animation state inside the draw phase, not composition or layout.
    return drawWithContent {
        val strength = opacity
        if (strength > 0f) {
            val dx = if (round) 5.dp.toPx() else 4.dp.toPx()
            val dy = if (round) 5.dp.toPx() else 2.dp.toPx()
            val w = size.width - 2f * dx
            val h = size.height - 2f * dy
            if (w > 0f && h > 0f) {
                val radius = if (round) minOf(w, h) / 2f else minOf(12.dp.toPx(), w / 2f, h / 2f)
                drawRoundRect(
                    color = ink.copy(alpha = strength),
                    topLeft = Offset(dx, dy),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(radius, radius),
                )
            }
        }
        drawContent()
    }
}

@Composable
internal fun Modifier.liteClickable(
    enabled: Boolean = true,
    role: Role? = null,
    onClick: () -> Unit,
): Modifier {
    val source = remember { MutableInteractionSource() }
    return litePressTint(source).clickable(
        interactionSource = source,
        indication = null,
        enabled = enabled,
        role = role,
        onClick = onClick,
    )
}

@Composable
internal fun Modifier.liteToggleable(
    value: Boolean,
    enabled: Boolean = true,
    role: Role? = null,
    round: Boolean = false,
    onValueChange: (Boolean) -> Unit,
): Modifier {
    val source = remember { MutableInteractionSource() }
    return litePressTint(source, round).toggleable(
        value = value,
        interactionSource = source,
        indication = null,
        enabled = enabled,
        role = role,
        onValueChange = onValueChange,
    )
}

@Composable
internal fun Modifier.liteTriStateToggleable(
    state: ToggleableState,
    enabled: Boolean = true,
    role: Role? = null,
    onClick: () -> Unit,
): Modifier {
    val source = remember { MutableInteractionSource() }
    return litePressTint(source).triStateToggleable(
        state = state,
        interactionSource = source,
        indication = null,
        enabled = enabled,
        role = role,
        onClick = onClick,
    )
}

@Composable
internal fun Modifier.liteIconPress(source: InteractionSource): Modifier {
    val pressed by source.collectIsPressedAsState()
    val focused by source.collectIsFocusedAsState()
    val opacity by animateFloatAsState(
        targetValue = if (pressed || focused) 0.75f else 1f,
        animationSpec = tween(if (pressed || focused) 80 else 120),
        label = "lite_icon_press",
    )
    return graphicsLayer { alpha = opacity }
}

@Composable
internal fun LiteMenuItem(text: @Composable () -> Unit, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = 4.dp)
            .clip(LiteShapes.icon)
            .liteClickable(role = Role.Button, onClick = onClick)
            .heightIn(min = LiteSpacing.touch)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProvideTextStyle(MaterialTheme.typography.bodyLarge) { text() }
    }
}
