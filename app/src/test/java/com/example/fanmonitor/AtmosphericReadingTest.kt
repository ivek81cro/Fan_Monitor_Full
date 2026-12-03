package com.example.fanmonitor

import com.example.fanmonitor.model.parseReading
import org.junit.Assert.*
import org.junit.Test

class AtmosphericReadingTest {
    @Test fun missingOrInvalidValuesDoNotBecomeReadings() {
        assertEquals(22.5, parseReading("cycle", 1796320000000L, 22.5)!!.value, 0.0)
        assertNull(parseReading("cycle", 1796320000000L, null))
        assertNull(parseReading("cycle", 0L, 22.5))
        assertNull(parseReading("cycle", 1796320000000L, Double.NaN))
    }
}
