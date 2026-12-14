package com.lyria.reader.core.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TransferMeterTest {
    @Test fun noSpeedWithoutSamples() = assertEquals(0L, TransferMeter().bytesPerSecond())

    @Test fun speedFromWindow() {
        val m = TransferMeter()
        m.sample(0, 0); m.sample(1_000, 500_000); m.sample(2_000, 1_000_000)
        assertEquals(500_000L, m.bytesPerSecond())
    }

    @Test fun oldSamplesLeaveTheWindow() {
        val m = TransferMeter(windowMs = 2_000)
        m.sample(0, 0); m.sample(1_000, 1_000_000)
        m.sample(10_000, 1_000_000); m.sample(11_000, 1_000_100)
        assertEquals(100L, m.bytesPerSecond())
    }

    @Test fun etaAndEstimate() {
        assertEquals(10L, TransferMeter.etaSeconds(1_000, 100))
        assertEquals(11L, TransferMeter.etaSeconds(1_001, 100))
        assertNull(TransferMeter.etaSeconds(1_000, 0))
        assertEquals(10_000L, TransferMeter.estimateTotal(2_000, 2, 10))
        assertNull(TransferMeter.estimateTotal(0, 0, 10))
    }
}
