package com.example.fanmonitor.model

data class Reading(val id: String, val timestamp: Long, val value: Double)

/** Timestamps in the shared schema are milliseconds. */
fun parseReading(id: String, timestamp: Any?, value: Any?): Reading? {
    val number = timestamp as? Number ?: return null
    val time = number.toLong()
    val numericValue = (value as? Number)?.toDouble() ?: return null
    if (time <= 0 || number.toDouble() != time.toDouble() || !numericValue.isFinite()) return null
    return Reading(id, time, numericValue)
}
