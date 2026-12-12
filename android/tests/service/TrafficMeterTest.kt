package com.follow.clash.service

import com.follow.clash.service.models.Traffic
import com.follow.clash.service.models.splitTrafficText
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TrafficMeterTest {
    private class FakeWatch {
        var opened = 0
        var closed = 0
        val samples = mutableMapOf<Boolean, (Long, Long, Long, Long) -> Unit>()
        var lose: (() -> Unit)? = null

        fun open(
            onlyProxy: Boolean,
            onLost: () -> Unit,
            onTraffic: (Long, Long, Long, Long) -> Unit,
        ): AutoCloseable {
            opened++
            lose = onLost
            samples[onlyProxy] = onTraffic
            return AutoCloseable { closed++ }
        }

        fun sampleAll(up: Long, down: Long) = samples.getValue(false)(up, down, up, down)

        fun sampleProxy(up: Long, down: Long) = samples.getValue(true)(up, down, up, down)
    }

    private fun splitText(proxyUp: Long, directUp: Long) = splitTrafficText(
        proxySpeed = Traffic(proxyUp, 0),
        directSpeed = Traffic(directUp, 0),
        proxyTotal = Traffic(proxyUp, 0),
        directTotal = Traffic(directUp, 0),
    )

    @Test
    fun `only a changed speed reaches the notification`() =
        runTest {
            val watch = FakeWatch()
            val texts = mutableListOf<String>()
            val collecting = launch { speedTexts(false, watch::open).toList(texts) }
            runCurrent()

            repeat(3) {
                watch.sampleAll(0, 0)
                watch.sampleProxy(0, 0)
            }
            watch.sampleAll(3072, 0)
            watch.sampleProxy(2048, 0)
            watch.sampleProxy(2048, 0)
            watch.sampleAll(0, 0)
            watch.sampleProxy(0, 0)
            runCurrent()

            assertEquals(
                listOf(
                    idleSpeedText,
                    idleSpeedText,
                    splitText(proxyUp = 0, directUp = 3072),
                    splitText(proxyUp = 2048, directUp = 1024),
                    splitText(proxyUp = 2048, directUp = 0),
                    idleSpeedText,
                ),
                texts,
            )
            collecting.cancel()
            runCurrent()
            assertEquals(2 to 2, watch.opened to watch.closed)
        }

    @Test
    fun `a reopened watch shows the speed it starts from, not the one before the loss`() =
        runTest {
            val watch = FakeWatch()
            val texts = mutableListOf<String>()
            val collecting = launch { speedTexts(false, watch::open).toList(texts) }
            runCurrent()
            watch.sampleAll(2048, 0)
            watch.sampleProxy(2048, 0)
            runCurrent()

            watch.lose!!()
            advanceTimeBy(1_000)
            runCurrent()
            watch.sampleAll(0, 0)
            watch.sampleProxy(0, 0)
            runCurrent()

            assertEquals(
                listOf(idleSpeedText, splitText(proxyUp = 2048, directUp = 0), idleSpeedText),
                texts,
            )
            collecting.cancel()
        }

    @Test
    fun `a watch the Core drops opens again a second later`() =
        runTest {
            val watch = FakeWatch()
            val collecting = launch { speedTexts(false, watch::open).collect {} }
            runCurrent()

            watch.lose!!()
            runCurrent()
            assertEquals(2 to 2, watch.opened to watch.closed)
            advanceTimeBy(999)
            runCurrent()
            assertEquals(2, watch.opened)
            advanceTimeBy(1)
            runCurrent()
            assertEquals(4, watch.opened)
            collecting.cancel()
        }
}
