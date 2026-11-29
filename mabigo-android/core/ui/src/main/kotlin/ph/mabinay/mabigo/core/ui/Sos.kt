package ph.mabinay.mabigo.core.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ph.mabinay.mabigo.core.designsystem.R as DsR
import ph.mabinay.mabigo.core.designsystem.component.MabiButton
import ph.mabinay.mabigo.core.designsystem.component.MabiButtonStyle
import ph.mabinay.mabigo.core.designsystem.theme.MabiColors
import ph.mabinay.mabigo.core.network.SosDelivery

/** How long SOS must be held (prompt 10). */
const val SOS_HOLD_MILLIS = 2_000

/**
 * SOS button: press and HOLD for 2 s; a ring fills while held and the SOS fires when it is full.
 * A short tap only shows a hint, so it cannot be sent by accident. TalkBack: double-tap shows the
 * hint, double-tap-and-hold (long click) sends.
 */
@Composable
fun SosHoldButton(onActivated: () -> Unit, modifier: Modifier = Modifier, holdMillis: Int = SOS_HOLD_MILLIS) {
    val progress = remember { Animatable(0f) }
    var hint by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val activate by rememberUpdatedState(onActivated)
    val label = stringResource(R.string.sos_hold_label)
    val description = stringResource(R.string.sos_hold_a11y)
    LaunchedEffect(hint) {
        if (hint) {
            delay(3_000)
            hint = false
        }
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MabiColors.Danger)
                .semantics(mergeDescendants = true) {
                    role = Role.Button
                    contentDescription = description
                    onClick(label = label) { hint = true; true }
                    onLongClick(label = label) { activate(); true }
                }
                .pointerInput(holdMillis) {
                    detectTapGestures(
                        onPress = {
                            val fill = scope.launch {
                                progress.snapTo(0f)
                                progress.animateTo(1f, tween(holdMillis, easing = LinearEasing))
                                activate()
                                progress.snapTo(0f)
                            }
                            tryAwaitRelease()
                            if (fill.isActive) {
                                fill.cancel()
                                if (progress.value < SHORT_TAP_FRACTION) hint = true
                                scope.launch { progress.animateTo(0f, tween(150)) }
                            }
                        },
                    )
                }
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = { progress.value },
                    color = MabiColors.White,
                    trackColor = MabiColors.White.copy(alpha = 0.3f),
                    strokeWidth = 4.dp,
                    modifier = Modifier.size(40.dp),
                )
                Text(stringResource(R.string.sos_short), style = MaterialTheme.typography.labelMedium, color = MabiColors.White, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(12.dp))
            Text(label, style = MaterialTheme.typography.titleMedium, color = MabiColors.White)
        }
        if (hint) {
            Text(
                stringResource(R.string.sos_hold_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MabiColors.Danger,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

private const val SHORT_TAP_FRACTION = 0.25f

/**
 * Full-screen SOS screen (prompt 10): "Sending…" (queued while there is no signal), then "Sent",
 * with "Call LGU hotline" and "Call 911" (ACTION_DIAL, no CALL_PHONE permission) always available.
 */
@Composable
fun SosScreen(delivery: SosDelivery, hotline: String?, emergencyNumber: String, onClose: () -> Unit) {
    if (delivery == SosDelivery.Idle) return
    val context = LocalContext.current
    val number = (delivery as? SosDelivery.Sent)?.response?.lguHotline?.takeIf { it.isNotBlank() } ?: hotline
    val emergency = (delivery as? SosDelivery.Sent)?.response?.emergencyNumber ?: emergencyNumber
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)) {
        Column(
            Modifier
                .fillMaxSize()
                .background(MabiColors.Background)
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(Modifier.size(96.dp).background(MabiColors.Danger, RoundedCornerShape(48.dp)), contentAlignment = Alignment.Center) {
                Icon(painterResource(DsR.drawable.ic_mabi_error), contentDescription = null, tint = MabiColors.White, modifier = Modifier.size(48.dp))
            }
            Text(stringResource(R.string.sos_screen_title), style = MaterialTheme.typography.headlineMedium, color = MabiColors.Navy, textAlign = TextAlign.Center)
            SosStatusLine(delivery)
            number?.let { MabiButton(stringResource(R.string.sos_call_hotline, it), onClick = { dial(context, it) }, style = MabiButtonStyle.Dark, leadingIcon = DsR.drawable.ic_mabi_call, modifier = Modifier.fillMaxWidth()) }
            MabiButton(stringResource(R.string.sos_call_emergency, emergency), onClick = { dial(context, emergency) }, leadingIcon = DsR.drawable.ic_mabi_call, modifier = Modifier.fillMaxWidth())
            if (number == null) {
                Text(stringResource(R.string.sos_no_hotline), style = MaterialTheme.typography.bodySmall, color = MabiColors.Slate, textAlign = TextAlign.Center)
            }
            MabiButton(stringResource(R.string.sos_close), onClick = onClose, style = MabiButtonStyle.Ghost, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun SosStatusLine(delivery: SosDelivery) {
    val (text, busy) = when (delivery) {
        is SosDelivery.Sending -> stringResource(if (delivery.waitingForNetwork) R.string.sos_queued else R.string.sos_sending) to true
        is SosDelivery.Sent -> (delivery.response.message?.takeIf { it.isNotBlank() } ?: stringResource(R.string.sos_sent_body)) to false
        is SosDelivery.Failed -> when {
            delivery.noLocation -> stringResource(R.string.sos_no_location)
            else -> delivery.error?.toUiText()?.asString() ?: stringResource(R.string.error_generic)
        } to false
        SosDelivery.Idle -> "" to false
    }
    Column(
        Modifier.fillMaxWidth().background(MabiColors.White, RoundedCornerShape(16.dp)).padding(16.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Assertive },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val title = when (delivery) {
            is SosDelivery.Sending -> R.string.sos_status_sending
            is SosDelivery.Sent -> R.string.sos_status_sent
            else -> R.string.sos_status_failed
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (busy) {
                CircularProgressIndicator(color = MabiColors.Pink, strokeWidth = 3.dp, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(stringResource(title), style = MaterialTheme.typography.titleLarge, color = when (delivery) { is SosDelivery.Failed -> MabiColors.Danger; is SosDelivery.Sent -> MabiColors.SuccessText; else -> MabiColors.Navy })
        }
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MabiColors.Ink, textAlign = TextAlign.Center)
    }
}
