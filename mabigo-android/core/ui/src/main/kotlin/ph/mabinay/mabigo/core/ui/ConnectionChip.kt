package ph.mabinay.mabigo.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import ph.mabinay.mabigo.core.designsystem.component.StatusChip
import ph.mabinay.mabigo.core.designsystem.component.StatusTone

/**
 * What the connection chip says (prompt 09 task 1): "Live", "Reconnecting…" or
 * "Offline: last updated 40 s ago".
 */
sealed interface ConnectionStatus {
    /** Socket connected (and the channel subscribed): updates arrive instantly. */
    data object Live : ConnectionStatus

    /** Socket down but the phone has internet: polling every few seconds while it reconnects. */
    data object Reconnecting : ConnectionStatus

    /** No internet, or nothing from the server for a while. [secondsAgo] null = never updated. */
    data class Offline(val secondsAgo: Long?) : ConnectionStatus

    companion object {
        /** Without the socket, no successful update for this long counts as offline. */
        const val OFFLINE_AFTER_SECONDS = 30L

        /**
         * @param isLive socket connected + subscribed (RealtimeClient.connectionState / RideUpdate.Live)
         * @param isOnline NetworkMonitor.isOnline
         * @param lastUpdateAgeSeconds seconds since the last update from the server (socket or polling)
         * @param pollingOnly no socket server is configured (e.g. shared hosting): polling is the normal
         *   way to get updates, so a fresh poll shows as Live instead of a permanent "Reconnecting…".
         */
        fun of(isLive: Boolean, isOnline: Boolean, lastUpdateAgeSeconds: Long?, pollingOnly: Boolean = false): ConnectionStatus = when {
            !isOnline -> Offline(lastUpdateAgeSeconds)
            isLive -> Live
            lastUpdateAgeSeconds != null && lastUpdateAgeSeconds >= OFFLINE_AFTER_SECONDS -> Offline(lastUpdateAgeSeconds)
            pollingOnly && lastUpdateAgeSeconds != null -> Live
            else -> Reconnecting
        }
    }
}

/** The small chip shown on the ride / trip / home screens of both apps. */
@Composable
fun ConnectionChip(status: ConnectionStatus, modifier: Modifier = Modifier) {
    val (text, tone) = when (status) {
        ConnectionStatus.Live -> stringResource(R.string.connection_live) to StatusTone.Success
        ConnectionStatus.Reconnecting -> stringResource(R.string.connection_reconnecting) to StatusTone.Warning
        is ConnectionStatus.Offline -> {
            val s = status.secondsAgo
            when {
                s == null -> stringResource(R.string.connection_offline)
                s < 60 -> stringResource(R.string.connection_offline_seconds, s.toInt())
                else -> stringResource(R.string.connection_offline_minutes, (s / 60).toInt())
            } to StatusTone.Danger
        }
    }
    StatusChip(text, tone, modifier)
}
