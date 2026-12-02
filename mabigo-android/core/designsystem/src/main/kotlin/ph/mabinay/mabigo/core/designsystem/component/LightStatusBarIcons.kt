package ph.mabinay.mabigo.core.designsystem.component

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * White clock/battery icons while a navy header is under the status bar (the app draws edge to edge).
 * Counted, because during a screen transition the new screen enters before the old one leaves.
 */
@Composable
fun LightStatusBarIcons() {
    val view = LocalView.current
    DisposableEffect(view) {
        val activity = view.context.findActivity()
        fun apply(delta: Int) {
            navyHeaders += delta
            val window = activity?.window ?: return
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = navyHeaders == 0
        }
        apply(+1)
        onDispose { apply(-1) }
    }
}

private var navyHeaders = 0

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
