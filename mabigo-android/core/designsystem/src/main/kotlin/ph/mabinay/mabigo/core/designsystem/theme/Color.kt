package ph.mabinay.mabigo.core.designsystem.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/** Brand tokens from 00-PROJECT-BRIEF.md section 6 + the prototype's CSS variables. */
object MabiColors {
    val Navy = Color(0xFF0A1235)
    val Navy2 = Color(0xFF121C4A)
    val DeepNavy = Color(0xFF1B2760)
    val Pink = Color(0xFFD81B60)
    val BrightPink = Color(0xFFFF3D7F)
    val PinkTint = Color(0xFFFFF0F5)
    val Slate = Color(0xFF64748B)
    val Success = Color(0xFF22C55E)
    val SuccessTint = Color(0xFFECFDF5)
    val SuccessText = Color(0xFF15803D)
    val Amber = Color(0xFFF59E0B)
    val AmberTint = Color(0xFFFFF7E6)
    val Danger = Color(0xFFDC2626)
    val DangerTint = Color(0xFFFEF2F2)
    val Ink = Color(0xFF0F172A)
    val Line = Color(0xFFE5E7EF)
    val Background = Color(0xFFF4F5FA)
    val InputBackground = Color(0xFFFAFBFF)
    val Muted = Color(0xFFAAB3DC)
    val Disabled = Color(0xFFCBD5E1)
    val White = Color.White

    /** Pink 135deg gradient used by primary buttons and the logo pin. */
    val PinkGradient = Brush.linearGradient(listOf(Pink, BrightPink))

    /** Navy gradient used by splash / headers. */
    val NavyGradient = Brush.verticalGradient(listOf(DeepNavy, Navy))
}
