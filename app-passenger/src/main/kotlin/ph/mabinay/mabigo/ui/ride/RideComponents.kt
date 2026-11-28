package ph.mabinay.mabigo.ui.ride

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
import ph.mabinay.mabigo.ui.common.dial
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

/** Driver card: initials avatar, name, LGU Verified badge, plate, vehicle, rating. */
@Composable
fun DriverCard(driver: DriverCardDto, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .background(MabiColors.White, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(52.dp).background(MabiColors.DeepNavy, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(initials(driver.name), style = MaterialTheme.typography.titleMedium, color = MabiColors.White)
        }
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
            driver.plate?.let {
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

internal fun initials(name: String?): String =
    name.orEmpty().split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifBlank { "?" }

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
fun SosDialogs(state: SosState, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    when (state) {
        SosState.Idle -> Unit
        SosState.Confirming, SosState.Sending -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.sos_title)) },
            text = { Text(stringResource(R.string.sos_body)) },
            confirmButton = {
                TextButton(onClick = onConfirm, enabled = state == SosState.Confirming) {
                    Text(stringResource(if (state == SosState.Sending) R.string.sos_sending else R.string.sos_send), color = MabiColors.Danger)
                }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
        )
        is SosState.Sent -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.sos_sent_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(state.message ?: stringResource(R.string.sos_sent_body))
                    state.hotline?.let { MabiButton(stringResource(R.string.sos_call_lgu, it), onClick = { dial(context, it) }, style = MabiButtonStyle.Dark) }
                    MabiButton(stringResource(R.string.sos_call_emergency, state.emergency), onClick = { dial(context, state.emergency) })
                }
            },
            confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_ok)) } },
        )
        is SosState.Failed -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.sos_failed_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(state.message.asString(), textAlign = TextAlign.Start)
                    MabiButton(stringResource(R.string.sos_call_emergency, state.emergency), onClick = { dial(context, state.emergency) })
                }
            },
            confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_ok)) } },
        )
    }
}

@Composable
fun Dot(color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) =
    Box(modifier.size(10.dp).background(color, CircleShape))
