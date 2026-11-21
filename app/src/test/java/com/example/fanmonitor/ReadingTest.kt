package com.example.fanmonitor

import com.example.fanmonitor.model.parseReading
import org.junit.Assert.*
import org.junit.Test

class ReadingTest {
    @Test fun timestampsAreMilliseconds() {
        assertEquals(1795204264000L, parseReading("b", 1795204264000L, 42.25)!!.timestamp)
        assertEquals(1234L, parseReading("c", 1234L, 1)!!.timestamp)
    }
    @Test fun invalidReadingsAreRejected() {
        assertNull(parseReading("a", 0, 1))
        assertNull(parseReading("a", null, 1))
        assertNull(parseReading("a", 1, null))
        assertNull(parseReading("a", 1, Double.NaN))
    }
    @Test fun equalTimesKeepDistinctIds() {
        assertNotEquals(parseReading("a", 1000, 1), parseReading("b", 1000, 1))
    }
}
