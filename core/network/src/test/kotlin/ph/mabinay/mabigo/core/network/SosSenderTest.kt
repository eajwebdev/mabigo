package ph.mabinay.mabigo.core.network

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ph.mabinay.mabigo.core.model.GeoPoint
import ph.mabinay.mabigo.core.network.error.ApiError
import ph.mabinay.mabigo.core.network.model.SosResponse

@OptIn(ExperimentalCoroutinesApi::class)
class SosSenderTest {
    private class Net(online: Boolean) : NetworkMonitor {
        val flow = MutableStateFlow(online)
        override val isOnline: Flow<Boolean> = flow
    }

    private val here = GeoPoint(9.73, 122.92)
    private val ok = SosResponse(sosId = 1, message = "Help is on the way", lguHotline = "0917", emergencyNumber = "911")

    @Test
    fun `offline SOS is queued and sent when the signal returns`() = runTest {
        val net = Net(online = false)
        val sender = SosSender(net, backgroundScope, listOf(1_000))
        val sentAt = mutableListOf<GeoPoint>()
        sender.send(7, { here }) { sentAt += it; ApiResult.Success(ok) }
        runCurrent()
        assertEquals(SosDelivery.Sending(7, 1, waitingForNetwork = true), sender.state.value)
        assertTrue(sentAt.isEmpty())

        net.flow.value = true
        runCurrent()
        assertEquals(listOf(here), sentAt)
        assertEquals(SosDelivery.Sent(7, ok), sender.state.value)
    }

    @Test
    fun `network errors are retried with backoff, 4xx is final`() = runTest {
        val sender = SosSender(Net(true), backgroundScope, listOf(2_000, 4_000))
        var calls = 0
        sender.send(7, { here }) { calls++; if (calls < 3) ApiResult.Failure(ApiError.Timeout) else ApiResult.Success(ok) }
        runCurrent()
        assertEquals(1, calls)
        assertEquals(SosDelivery.Sending(7, 1, waitingForNetwork = true), sender.state.value)
        advanceTimeBy(2_001)
        assertEquals(2, calls)
        advanceTimeBy(4_001)
        assertEquals(3, calls)
        assertTrue(sender.state.value is SosDelivery.Sent)

        val refused = ApiError.Forbidden("Not your ride")
        sender.send(8, { here }) { ApiResult.Failure(refused) }
        runCurrent()
        assertEquals(SosDelivery.Failed(8, refused), sender.state.value)
    }

    @Test
    fun `no location at all fails, a second tap while sending is ignored`() = runTest {
        val sender = SosSender(Net(false), backgroundScope, listOf(1_000))
        sender.send(7, { null }) { ApiResult.Success(ok) }
        runCurrent()
        assertEquals(SosDelivery.Failed(7, null, noLocation = true), sender.state.value)

        var locations = 0
        sender.send(9, { locations++; here }) { ApiResult.Success(ok) }
        sender.send(9, { locations++; here }) { ApiResult.Success(ok) }
        runCurrent()
        assertEquals(1, locations)
        assertTrue(SosSender.isRetryable(ApiError.Network))
        assertTrue(!SosSender.isRetryable(ApiError.NotFound("gone")))
    }
}
