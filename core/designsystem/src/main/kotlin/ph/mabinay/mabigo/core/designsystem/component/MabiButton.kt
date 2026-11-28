package ph.mabinay.mabigo.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ph.mabinay.mabigo.core.designsystem.R
import ph.mabinay.mabigo.core.designsystem.theme.MabiColors
import ph.mabinay.mabigo.core.designsystem.theme.MabiDimens
import ph.mabinay.mabigo.core.designsystem.theme.MabiGoTheme

enum class MabiButtonStyle {
    /** Pink gradient: the main action of a screen ("Book MabiGo", "Go Online"). */
    Primary,

    /** Solid navy: secondary strong action. */
    Dark,

    /** White with border: cancel / less important actions. */
    Ghost,
}

/**
 * Large (54 dp) MabiGo button. Shows a spinner and ignores taps while [loading].
 */
@Composable
fun MabiButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: MabiButtonStyle = MabiButtonStyle.Primary,
    enabled: Boolean = true,
    loading: Boolean = false,
    @DrawableRes leadingIcon: Int? = null,
) {
    val shape = MaterialTheme.shapes.medium
    val active = enabled && !loading
    val contentColor = when (style) {
        MabiButtonStyle.Ghost -> MabiColors.Navy
        else -> Color.White
    }
    val background: Modifier = when {
        !enabled -> Modifier.background(MabiColors.Disabled, shape)
        style == MabiButtonStyle.Primary -> Modifier.background(MabiColors.PinkGradient, shape)
        style == MabiButtonStyle.Dark -> Modifier.background(MabiColors.Navy, shape)
        else -> Modifier.background(Color.White, shape)
    }
    Button(
        onClick = { if (active) onClick() },
        enabled = enabled,
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = contentColor,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = Color.White,
        ),
        border = if (style == MabiButtonStyle.Ghost && enabled) BorderStroke(1.5.dp, MabiColors.Line) else null,
        contentPadding = PaddingValues(horizontal = 16.dp),
        // The gradient / solid fill is drawn behind the (transparent) Material button.
        modifier = modifier
            .defaultMinSize(minHeight = MabiDimens.ButtonHeight)
            .clip(shape)
            .then(background),
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = contentColor,
                strokeWidth = 2.5.dp,
            )
            Spacer(Modifier.width(10.dp))
        } else if (leadingIcon != null) {
            Icon(painterResource(leadingIcon), contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF4F5FA)
@Composable
private fun MabiButtonPreview() {
    MabiGoTheme {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MabiButton("Book MabiGo", onClick = {}, modifier = Modifier.fillMaxWidth())
            MabiButton("Go Online", onClick = {}, style = MabiButtonStyle.Dark, modifier = Modifier.fillMaxWidth())
            MabiButton("Cancel", onClick = {}, style = MabiButtonStyle.Ghost, modifier = Modifier.fillMaxWidth())
            MabiButton("Booking…", onClick = {}, loading = true, modifier = Modifier.fillMaxWidth())
            MabiButton("Retry", onClick = {}, leadingIcon = R.drawable.ic_mabi_refresh, enabled = false, modifier = Modifier.fillMaxWidth())
        }
    }
}
