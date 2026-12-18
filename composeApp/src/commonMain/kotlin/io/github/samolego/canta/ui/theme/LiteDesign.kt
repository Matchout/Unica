package io.github.samolego.canta.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

internal object LiteShapes {
    val tag = RoundedCornerShape(8.dp)
    val icon = RoundedCornerShape(12.dp)
    val card = RoundedCornerShape(20.dp)
    val cardTop = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    val cardBottom = RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp)
    val selectionTop = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
    val selectionBottom = RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp)
    val dialogRadius = 28.dp
    val dialog = RoundedCornerShape(dialogRadius)
    val pill = CircleShape
}

internal object LiteSpacing {
    val page = 16.dp
    val gap = 8.dp
    val card = 12.dp
    val touch = 48.dp
}
