package io.github.samolego.canta.ui.component

import io.github.samolego.canta.ui.theme.LiteSpacing

import io.github.samolego.canta.ui.theme.LiteShapes

import androidx.compose.ui.draw.clip

import androidx.compose.ui.state.ToggleableState

import androidx.compose.foundation.selection.triStateToggleable

import androidx.compose.foundation.layout.size

import androidx.compose.foundation.layout.Box

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp

/**
 * A checkbox with a label, where the whole row is one accessible toggle
 * (tapping the label toggles it too).
 */
@Composable
fun CheckboxRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    textStyle: TextStyle = MaterialTheme.typography.bodyMedium,
    indeterminate: Boolean = false,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(LiteShapes.card)
            .liteTriStateToggleable(
                state = if (indeterminate) ToggleableState.Indeterminate else if (checked) ToggleableState.On else ToggleableState.Off,
                enabled = enabled,
                role = Role.Checkbox,
                onClick = { onCheckedChange(!checked) },
            )
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = textStyle, modifier = Modifier.weight(1f))
        Spacer(modifier = Modifier.width(8.dp))
        Box(Modifier.size(LiteSpacing.touch), contentAlignment = Alignment.Center) {
            LiteSelectionMark(checked = checked, enabled = enabled, indeterminate = indeterminate)
        }
    }
}
