package com.follow.clash.service

import com.follow.clash.common.GlobalState
import com.follow.clash.core.Core
import com.follow.clash.service.models.Traffic
import com.follow.clash.service.models.idleSplitTrafficText
import com.follow.clash.service.models.minus
import com.follow.clash.service.models.splitTrafficText
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.retryWhen
import java.util.concurrent.atomic.AtomicReference

private const val REOPEN_DELAY_MILLIS = 1_000L

internal val idleSpeedText = idleSplitTrafficText

private class WatchLost : Exception()

private class TrafficSample(
    val speed: Traffic,
    val total: Traffic,
)

/**
 * Emits only when the text changes; the Core sends only changed samples, so an
 * idle tunnel wakes neither side. Both counter sets are watched so the
 * notification can show proxy and direct traffic side by side, whichever
 * scope the statistics setting picked for the dashboard.
 */
internal fun speedTexts(
    @Suppress("UNUSED_PARAMETER") onlyStatisticsProxy: Boolean,
    watchTraffic: (
        Boolean,
        () -> Unit,
        (Long, Long, Long, Long) -> Unit,
    ) -> AutoCloseable = Core::watchTraffic,
): Flow<String> =
    callbackFlow {
        val shown = AtomicReference<String?>(null)
        val all = AtomicReference<TrafficSample?>(null)
        val proxy = AtomicReference<TrafficSample?>(null)

        fun emitSplit() {
            val allSample = all.get() ?: return
            val proxySample = proxy.get() ?: return
            val text = splitTrafficText(
                proxySpeed = proxySample.speed,
                directSpeed = allSample.speed - proxySample.speed,
                proxyTotal = proxySample.total,
                directTotal = allSample.total - proxySample.total,
            )
            if (shown.getAndSet(text) != text) trySend(text)
        }

        fun watch(onlyProxy: Boolean, slot: AtomicReference<TrafficSample?>) =
            watchTraffic(onlyProxy, { close(WatchLost()) }) { up, down, totalUp, totalDown ->
                slot.set(TrafficSample(Traffic(up, down), Traffic(totalUp, totalDown)))
                emitSplit()
            }

        val watches = listOf(watch(false, all), watch(true, proxy))
        awaitClose { watches.forEach { it.close() } }
    }.retryWhen { error, _ ->
        if (error !is WatchLost) GlobalState.log("Unable to read traffic: $error")
        delay(REOPEN_DELAY_MILLIS)
        true
    }.onStart {
        emit(idleSpeedText)
    }
