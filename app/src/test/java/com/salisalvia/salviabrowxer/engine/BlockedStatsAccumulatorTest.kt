package com.salisalvia.salviabrowxer.engine

import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockedStatsAccumulatorTest {

    @Test
    fun `counts are separated by kind`() {
        val accumulator = BlockedStatsAccumulator()
        accumulator.recordAd()
        accumulator.recordAd()
        accumulator.recordTracker()

        val delta = accumulator.drain()

        assertEquals(2L, delta.ads)
        assertEquals(1L, delta.trackers)
        assertEquals(3L, delta.total)
    }

    @Test
    fun `record with kind flag routes correctly`() {
        val accumulator = BlockedStatsAccumulator()
        accumulator.record(isTracker = true)
        accumulator.record(isTracker = false)

        val delta = accumulator.drain()

        assertEquals(1L, delta.ads)
        assertEquals(1L, delta.trackers)
    }

    @Test
    fun `drain empties the accumulator so counts are never persisted twice`() {
        val accumulator = BlockedStatsAccumulator()
        accumulator.recordAd()

        val first = accumulator.drain()
        val second = accumulator.drain()

        assertEquals(1L, first.ads)
        assertTrue(second.isEmpty)
        assertEquals(0L, second.total)
    }

    @Test
    fun `empty accumulator reports empty drain`() {
        assertTrue(BlockedStatsAccumulator().drain().isEmpty)
    }

    @Test
    fun `concurrent records and drains never lose or duplicate a block`() {
        val accumulator = BlockedStatsAccumulator()
        val persisted = AtomicLong(0L)
        val threads = 4
        val perThread = 500
        val pool = Executors.newFixedThreadPool(threads)
        val start = CountDownLatch(1)
        try {
            repeat(threads) { threadIndex ->
                pool.execute {
                    start.await()
                    repeat(perThread) { index ->
                        accumulator.record(isTracker = (threadIndex + index) % 2 == 0)
                    }
                }
            }
            // Drain while the writers are running to exercise the read-and-reset race.
            repeat(20) {
                persisted.addAndGet(accumulator.drain().total)
                Thread.sleep(1)
            }
            start.countDown()
            pool.shutdown()
            assertTrue("workers did not finish", pool.awaitTermination(30, TimeUnit.SECONDS))
        } finally {
            pool.shutdownNow()
        }
        persisted.addAndGet(accumulator.drain().total)

        assertEquals((threads * perThread).toLong(), persisted.get())
    }
}
