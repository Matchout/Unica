package io.github.samolego.canta.ui.theme

import io.github.samolego.canta.ui.theme.LiteSpacing

import io.github.samolego.canta.ui.theme.LiteShapes

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LiteLight = lightColorScheme(
    primary = Color(0xFF1769D2), onPrimary = Color.White,
    primaryContainer = Color(0xFFDCEBFF), onPrimaryContainer = Color(0xFF123E78),
    secondary = Color(0xFF52667E), onSecondary = Color.White,
    secondaryContainer = Color(0xFFE8EDF5), onSecondaryContainer = Color(0xFF26384D),
    tertiary = Color(0xFF237A5A), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDDF4E8), onTertiaryContainer = Color(0xFF14573F),
    background = Color(0xFFF3F4F6), onBackground = Color(0xFF17191D),
    surface = Color.White, onSurface = Color(0xFF17191D), surfaceTint = Color(0xFF1769D2),
    surfaceVariant = Color(0xFFECEEF2), onSurfaceVariant = Color(0xFF606875),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF7F8FA),
    surfaceContainer = Color(0xFFF0F1F4), surfaceContainerHigh = Color(0xFFE8EBEF),
    surfaceContainerHighest = Color(0xFFE1E5EA),
    outline = Color(0xFF828B99), outlineVariant = Color(0xFFDDE1E7),
    error = Color(0xFFBA3040), onError = Color.White,
    errorContainer = Color(0xFFFFE4E6), onErrorContainer = Color(0xFF8B1728),
)

private val LiteDark = darkColorScheme(
    primary = Color(0xFF8CB9FF), onPrimary = Color(0xFF00316A),
    primaryContainer = Color(0xFF253F64), onPrimaryContainer = Color(0xFFD6E5FF),
    secondary = Color(0xFFB3C4DD), onSecondary = Color(0xFF28394E),
    secondaryContainer = Color(0xFF323C4A), onSecondaryContainer = Color(0xFFDFE7F3),
    tertiary = Color(0xFF80D3AB), onTertiary = Color(0xFF073D29),
    tertiaryContainer = Color(0xFF214C3B), onTertiaryContainer = Color(0xFFB9F0D3),
    background = Color(0xFF101114), onBackground = Color(0xFFF1F2F5),
    surface = Color(0xFF1D1F24), onSurface = Color(0xFFF1F2F5), surfaceTint = Color(0xFF8CB9FF),
    surfaceVariant = Color(0xFF2B2E35), onSurfaceVariant = Color(0xFFB8BEC9),
    surfaceContainerLowest = Color(0xFF101114), surfaceContainerLow = Color(0xFF191B20),
    surfaceContainer = Color(0xFF22242A), surfaceContainerHigh = Color(0xFF2C2E35),
    surfaceContainerHighest = Color(0xFF34363F),
    outline = Color(0xFF8991A0), outlineVariant = Color(0xFF3A3E47),
    error = Color(0xFFFFB1B9), onError = Color(0xFF650D1E),
    errorContainer = Color(0xFF59232D), onErrorContainer = Color(0xFFFFD9DE),
)

@Composable
fun CantaTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) LiteDark else LiteLight,
        typography = Typography,
        shapes = Shapes(
            extraSmall = LiteShapes.tag,
            small = LiteShapes.icon,
            medium = LiteShapes.card,
            large = LiteShapes.card,
            extraLarge = LiteShapes.dialog,
        ),
        content = content,
    )
}
