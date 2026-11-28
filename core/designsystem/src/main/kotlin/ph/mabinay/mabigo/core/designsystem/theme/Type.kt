package ph.mabinay.mabigo.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import ph.mabinay.mabigo.core.designsystem.R

/** Poppins (SIL Open Font License, see core/designsystem/POPPINS-OFL.txt). Bundled, no download. */
val Poppins = FontFamily(
    Font(R.font.poppins_regular, FontWeight.Normal),
    Font(R.font.poppins_medium, FontWeight.Medium),
    Font(R.font.poppins_semibold, FontWeight.SemiBold),
    Font(R.font.poppins_bold, FontWeight.Bold),
)

private fun style(weight: FontWeight, size: Int, line: Int, spacing: Double = 0.0) = TextStyle(
    fontFamily = Poppins,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = spacing.sp,
)

/** Bold for headings, Medium/Regular for body (brief section 6). Slightly large for sunlight readability. */
val MabiTypography = Typography(
    displayLarge = style(FontWeight.Bold, 44, 52),
    displayMedium = style(FontWeight.Bold, 36, 44),
    displaySmall = style(FontWeight.Bold, 30, 38),
    headlineLarge = style(FontWeight.Bold, 28, 36),
    headlineMedium = style(FontWeight.Bold, 24, 32),
    headlineSmall = style(FontWeight.Bold, 20, 28),
    titleLarge = style(FontWeight.Bold, 20, 28),
    titleMedium = style(FontWeight.SemiBold, 16, 24, 0.1),
    titleSmall = style(FontWeight.SemiBold, 14, 20, 0.1),
    bodyLarge = style(FontWeight.Normal, 16, 24),
    bodyMedium = style(FontWeight.Normal, 14, 20),
    bodySmall = style(FontWeight.Normal, 12, 16),
    labelLarge = style(FontWeight.SemiBold, 15, 20, 0.1),
    labelMedium = style(FontWeight.Medium, 12, 16, 0.3),
    labelSmall = style(FontWeight.Medium, 11, 14, 0.4),
)
