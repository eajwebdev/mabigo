package ph.mabinay.mabigo.core.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

/** Corner radii from the prototype: inputs 12, buttons 14, cards 18, sheets 22. */
val MabiShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(22.dp),
)

object MabiDimens {
    /** Minimum touch target (brief section 8: >= 48 dp). */
    val MinTouch = 48.dp
    val ButtonHeight = 54.dp
    val ScreenPadding = 16.dp
}

private val LightColors = lightColorScheme(
    primary = MabiColors.Pink,
    onPrimary = MabiColors.White,
    primaryContainer = MabiColors.PinkTint,
    onPrimaryContainer = MabiColors.Pink,
    secondary = MabiColors.Navy,
    onSecondary = MabiColors.White,
    secondaryContainer = MabiColors.DeepNavy,
    onSecondaryContainer = MabiColors.White,
    tertiary = MabiColors.Success,
    onTertiary = MabiColors.White,
    background = MabiColors.Background,
    onBackground = MabiColors.Ink,
    surface = MabiColors.White,
    onSurface = MabiColors.Ink,
    surfaceVariant = MabiColors.InputBackground,
    onSurfaceVariant = MabiColors.Slate,
    // Dialogs, date picker, menus: white instead of Material's default lavender.
    surfaceContainerLowest = MabiColors.White,
    surfaceContainerLow = MabiColors.White,
    surfaceContainer = MabiColors.White,
    surfaceContainerHigh = MabiColors.White,
    surfaceContainerHighest = MabiColors.InputBackground,
    outline = MabiColors.Line,
    outlineVariant = MabiColors.Line,
    error = MabiColors.Danger,
    onError = MabiColors.White,
    errorContainer = MabiColors.DangerTint,
    onErrorContainer = MabiColors.Danger,
)

/**
 * MabiGo Material 3 theme. Light only on purpose: high contrast in sunlight on cheap screens.
 */
@Composable
fun MabiGoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        typography = MabiTypography,
        shapes = MabiShapes,
        content = content,
    )
}
