package io.github.samolego.canta.ui.component

import androidx.compose.ui.unit.IntOffset

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
internal fun LiteSelectionMark(
    checked: Boolean,
    enabled: Boolean = true,
    indeterminate: Boolean = false,
    selectedColor: Color = MaterialTheme.colorScheme.primary,
    checkColor: Color = MaterialTheme.colorScheme.onPrimary,
) {
    val active = checked || indeterminate
    val fill by animateColorAsState(if (active) selectedColor else Color.Transparent, tween(150), label = "lite_check_fill")
    Surface(
        modifier = Modifier.size(24.dp).alpha(if (enabled) 1f else 0.35f),
        shape = CircleShape,
        color = fill,
        border = if (active) null else BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (indeterminate) {
                Box(Modifier.width(10.dp).height(2.dp).clip(CircleShape).background(checkColor))
            } else if (checked) {
                Icon(Icons.Default.Check, contentDescription = null, tint = checkColor, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
internal fun LiteSwitch(checked: Boolean) {
    val colors = MaterialTheme.colorScheme
    val track by animateColorAsState(if (checked) colors.primary else colors.surfaceContainerHighest, tween(180), label = "lite_switch_track")
    val offset by animateDpAsState(if (checked) 23.dp else 3.dp, tween(180), label = "lite_switch_thumb")
    Box(Modifier.width(48.dp).height(28.dp).clip(CircleShape).background(track)) {
        Box(Modifier.offset { IntOffset(offset.roundToPx(), 3.dp.roundToPx()) }.size(22.dp).clip(CircleShape)
            .background(if (checked) colors.onPrimary else colors.outline))
    }
}
