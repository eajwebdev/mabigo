package ph.mabinay.mabigo.ui.ride

import ph.mabinay.mabigo.core.ui.R as UiR
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ph.mabinay.mabigo.R
import ph.mabinay.mabigo.core.designsystem.R as DsR
import ph.mabinay.mabigo.core.designsystem.component.MabiButton
import ph.mabinay.mabigo.core.designsystem.component.MabiButtonStyle
import ph.mabinay.mabigo.core.designsystem.component.MabiTextField
import ph.mabinay.mabigo.core.designsystem.component.VerifiedBadge
import ph.mabinay.mabigo.core.designsystem.theme.MabiColors
import ph.mabinay.mabigo.core.network.model.DriverCardDto
import ph.mabinay.mabigo.core.ui.PersonAvatar
import ph.mabinay.mabigo.core.ui.dial
import ph.mabinay.mabigo.ui.home.labelRes

/** Pulsing pink rings ("radar") shown over the map while searching for a driver. */
@Composable
fun RadarPulse(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "radar")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1_800, easing = LinearEasing), RepeatMode.Restart),
        label = "radarProgress",
    )
    Canvas(modifier.size(220.dp)) {
        val maxR = size.minDimension / 2
        for (i in 0 until 3) {
            val p = (progress + i / 3f) % 1f
            drawCircle(
                color = MabiColors.Pink.copy(alpha = (1f - p) * 0.55f),
                radius = maxR * p,
                center = Offset(size.width / 2, size.height / 2),
                style = Stroke(width = 6f),
            )
        }
        drawCircle(MabiColors.Pink, radius = 18f, center = Offset(size.width / 2, size.height / 2))
    }
}

/**
 * Driver card: photo (initials fallback), name, LGU Verified badge, plate, vehicle, rating.
 * [large] = pickup verification (prompt 10): bigger photo and the plate in large type, so the
 * passenger can check the right driver came.
 */
@Composable
fun DriverCard(driver: DriverCardDto, modifier: Modifier = Modifier, large: Boolean = false) {
    Column(modifier.fillMaxWidth().background(MabiColors.White, RoundedCornerShape(18.dp)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        DriverCardRow(driver, large)
        if (large) {
            driver.plate?.let { plate ->
                Row(
                    Modifier.fillMaxWidth().background(MabiColors.AmberTint, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.ride_plate_label), style = MaterialTheme.typography.labelLarge, color = MabiColors.Slate, modifier = Modifier.weight(1f))
                    Text(plate, style = MaterialTheme.typography.headlineMedium, color = MabiColors.Navy, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun DriverCardRow(driver: DriverCardDto, large: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        PersonAvatar(photoUrl = driver.photoUrl, name = driver.name, size = if (large) 80.dp else 52.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(driver.name ?: stringResource(R.string.ride_driver_default), style = MaterialTheme.typography.titleMedium, color = MabiColors.Navy)
            if (driver.lguVerified) VerifiedBadge()
            val vehicle = listOfNotNull(
                driver.vehicleType?.let { stringResource(it.labelRes()) },
                driver.vehicleColor,
                driver.vehicleMake,
            ).joinToString(" · ")
            if (vehicle.isNotBlank()) Text(vehicle, style = MaterialTheme.typography.bodySmall, color = MabiColors.Slate)
        }
        Column(horizontalAlignment = Alignment.End) {
            driver.plate?.takeIf { !large }?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.titleSmall,
                    color = MabiColors.Navy,
                    modifier = Modifier.background(MabiColors.AmberTint, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
            val rating = driver.ratingAvg
            if (rating != null && driver.ratingCount > 0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(DsR.drawable.ic_mabi_star), null, tint = MabiColors.Amber, modifier = Modifier.size(16.dp))
                    Text(
                        stringResource(R.string.ride_driver_rating, rating, driver.ratingCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = MabiColors.Slate,
                    )
                }
            }
        }
    }
}

/** 1-5 stars, each a 48 dp touch target. */
@Composable
fun StarRating(score: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.Center) {
        for (i in 1..5) {
            val label = stringResource(R.string.rate_star_cd, i)
            Box(
                Modifier
                    .size(52.dp)
                    .clickable(role = Role.Button) { onChange(i) }
                    .semantics { contentDescription = label },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(DsR.drawable.ic_mabi_star),
                    null,
                    tint = if (i <= score) MabiColors.Amber else MabiColors.Disabled,
                    modifier = Modifier.size(40.dp),
                )
            }
        }
    }
}

@Composable
fun RatingPanel(
    score: Int,
    comment: String,
    submitting: Boolean,
    onScore: (Int) -> Unit,
    onComment: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.rate_title), style = MaterialTheme.typography.titleMedium, color = MabiColors.Navy)
        StarRating(score, onScore)
        MabiTextField(value = comment, onValueChange = onComment, label = stringResource(R.string.rate_comment), singleLine = false)
        MabiButton(stringResource(R.string.rate_submit), onClick = onSubmit, loading = submitting, enabled = score > 0, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun CancelRideDialog(onConfirm: (String?) -> Unit, onDismiss: () -> Unit) {
    val reasons = listOf(
        stringResource(R.string.cancel_reason_long_wait),
        stringResource(R.string.cancel_reason_changed_plans),
        stringResource(R.string.cancel_reason_other_ride),
        stringResource(R.string.cancel_reason_wrong_pickup),
        stringResource(R.string.cancel_reason_other),
    )
    var selected by remember { mutableStateOf(reasons.first()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.cancel_title)) },
        text = {
            Column {
                Text(stringResource(R.string.cancel_body), style = MaterialTheme.typography.bodyMedium)
                reasons.forEach { reason ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(selected = reason == selected, role = Role.RadioButton) { selected = reason },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = reason == selected, onClick = null, colors = RadioButtonDefaults.colors(selectedColor = MabiColors.Pink))
                        Spacer(Modifier.width(8.dp))
                        Text(reason, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(selected) }) { Text(stringResource(R.string.cancel_confirm), color = MabiColors.Danger) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel_keep)) } },
    )
}

@Composable
fun Dot(color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) =
    Box(modifier.size(10.dp).background(color, CircleShape))

/**
 * Where the ride is, at a glance: Coming -> Arrived -> On trip -> Done.
 * Read as one sentence by TalkBack ("Step 2 of 4: Arrived").
 */
@Composable
fun RideProgress(stage: RideStage, modifier: Modifier = Modifier) {
    val steps = listOf(R.string.ride_step_coming, R.string.ride_step_arrived, R.string.ride_step_on_trip, R.string.ride_step_done)
    val current = when (stage) {
        RideStage.DriverComing -> 0
        RideStage.DriverArrived -> 1
        RideStage.OnTrip -> 2
        RideStage.Completed -> 3
        else -> return
    }
    val summary = stringResource(R.string.ride_step_a11y, current + 1, steps.size, stringResource(steps[current]))
    Row(
        modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = summary },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        steps.forEachIndexed { index, label ->
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 5.dp)
                        .background(if (index <= current) MabiColors.Pink else MabiColors.Line, RoundedCornerShape(3.dp)),
                )
                Text(
                    stringResource(label),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (index == current) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (index <= current) MabiColors.Navy else MabiColors.Slate,
                )
            }
        }
    }
}
