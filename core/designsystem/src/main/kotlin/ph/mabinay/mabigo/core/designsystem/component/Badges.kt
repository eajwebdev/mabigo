package ph.mabinay.mabigo.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ph.mabinay.mabigo.core.designsystem.R
import ph.mabinay.mabigo.core.designsystem.theme.MabiColors
import ph.mabinay.mabigo.core.designsystem.theme.MabiGoTheme

/** Colour family of a [StatusChip]. */
enum class StatusTone(val container: Color, val content: Color, val dot: Color) {
    /** Online, approved, completed. */
    Success(MabiColors.SuccessTint, MabiColors.SuccessText, MabiColors.Success),

    /** Pending review, searching, offered. */
    Warning(MabiColors.AmberTint, Color(0xFFB45309), MabiColors.Amber),

    /** Suspended, rejected, cancelled, blocked. */
    Danger(MabiColors.DangerTint, MabiColors.Danger, MabiColors.Danger),

    /** On trip, accepted, informational. */
    Brand(MabiColors.PinkTint, MabiColors.Pink, MabiColors.Pink),

    /** Offline, expired, inactive. */
    Neutral(Color(0xFFEEF0F8), MabiColors.Slate, MabiColors.Disabled),
}

/** Small pill with a status dot, e.g. "Online", "Pending approval", "On trip". */
@Composable
fun StatusChip(
    text: String,
    tone: StatusTone,
    modifier: Modifier = Modifier,
    showDot: Boolean = true,
) {
    Row(
        modifier = modifier
            .background(tone.container, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showDot) {
            Box(Modifier.size(8.dp).background(tone.dot, CircleShape))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, style = MaterialTheme.typography.labelMedium, color = tone.content)
    }
}

/** "LGU Verified" badge shown on the driver card (brief section 3.4). */
@Composable
fun VerifiedBadge(
    modifier: Modifier = Modifier,
    text: String = stringResource(R.string.verified_badge),
) {
    Row(
        modifier = modifier
            .background(MabiColors.SuccessTint, RoundedCornerShape(50))
            .padding(start = 6.dp, end = 10.dp, top = 3.dp, bottom = 3.dp)
            .semantics { contentDescription = text },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_mabi_check_circle),
            contentDescription = null,
            tint = MabiColors.Success,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = MabiColors.SuccessText)
    }
}

@Preview(showBackground = true)
@Composable
private fun BadgesPreview() {
    MabiGoTheme {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusChip("Online", StatusTone.Success)
            StatusChip("Pending approval", StatusTone.Warning)
            StatusChip("Suspended", StatusTone.Danger)
            StatusChip("On trip", StatusTone.Brand)
            StatusChip("Offline", StatusTone.Neutral)
            VerifiedBadge()
        }
    }
}
