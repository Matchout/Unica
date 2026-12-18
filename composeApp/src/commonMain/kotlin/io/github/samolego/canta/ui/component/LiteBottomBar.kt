package io.github.samolego.canta.ui.component

import androidx.compose.ui.text.style.TextOverflow

import androidx.compose.runtime.remember

import androidx.compose.foundation.interaction.MutableInteractionSource

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.samolego.canta.generated.resources.*
import io.github.samolego.canta.ui.theme.LiteShapes
import io.github.samolego.canta.ui.theme.LiteSpacing
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun LiteBottomBar(selected: Int, onSelect: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val position by animateFloatAsState(selected.toFloat(), tween(150, easing = FastOutSlowInEasing), label = "lite_nav_position")
    val icons = listOf(Icons.Default.Apps, Icons.Default.RestoreFromTrash, Icons.Default.Settings)
    val labels = listOf(stringResource(Res.string.lite_nav_apps), stringResource(Res.string.lite_nav_restore), stringResource(Res.string.settings))
    Surface(color = colors.background) {
        BoxWithConstraints(Modifier.fillMaxWidth().navigationBarsPadding()
            .padding(horizontal = LiteSpacing.page, vertical = 4.dp)) {
            val tabWidth = maxWidth / 3
            Row(Modifier.fillMaxWidth().selectableGroup()) {
                icons.forEachIndexed { index, icon ->
                    val active = selected == index
                    val pressSource = remember { MutableInteractionSource() }
                    val tint = if (active) colors.primary else colors.onSurfaceVariant
                    Column(
                        Modifier.weight(1f).clip(LiteShapes.card)
                            .selectable(
                                selected = active,
                                interactionSource = pressSource,
                                indication = null,
                                role = Role.Tab,
                                onClick = { onSelect(index) },
                            )
                            .heightIn(min = LiteSpacing.touch).padding(vertical = 6.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                    ) {
                        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp).liteIconPress(pressSource))
                        Text(labels[index], color = tint, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(3.dp))
                    }
                }
            }
            // Indicator is an independent placement-only animation. No full-size pill or fade.
            Box(Modifier.matchParentSize()) {
                Box(Modifier.align(Alignment.BottomStart)
                    .offset { IntOffset((tabWidth * (position + 0.5f) - 8.dp).roundToPx(), 0) }
                    .padding(bottom = 6.dp).size(width = 16.dp, height = 3.dp)
                    .clip(LiteShapes.pill).background(colors.primary))
            }
        }
    }
}
