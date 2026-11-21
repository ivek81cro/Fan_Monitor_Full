package com.example.fanmonitor

import com.example.fanmonitor.data.SensorRepository
import com.example.fanmonitor.model.Device
import com.example.fanmonitor.model.Reading
import com.example.fanmonitor.model.Sensor
import com.example.fanmonitor.screens.details.DetailsViewModel
import com.example.fanmonitor.screens.details.HistoryRange
import com.example.fanmonitor.screens.home.HomeViewModel
import com.example.fanmonitor.screens.home.SensorKey
import org.junit.Assert.*
import org.junit.Test

private class FakeSensorRepository : SensorRepository {
    lateinit var devicesCallback: (Result<List<Device>>) -> Unit
    val readingCallbacks = mutableMapOf<SensorKey, (Result<Reading?>) -> Unit>()
    var cancelledReadings = 0
    var cancelledHistory = 0
    var historyStart = 0L
    var historyEnd = 0L
    lateinit var historyCallback: (Result<List<Reading>>) -> Unit
    override fun observeDevices(onResult: (Result<List<Device>>) -> Unit): () -> Unit {
        devicesCallback = onResult
        return {}
    }
    override fun observeLatestReading(deviceId: String, sensorId: String, onResult: (Result<Reading?>) -> Unit): () -> Unit {
        val key = SensorKey(deviceId, sensorId)
        readingCallbacks[key] = onResult
        return { readingCallbacks.remove(key); cancelledReadings++ }
    }
    override fun observeSensor(deviceId: String, sensorId: String, onResult: (Result<Sensor>) -> Unit): () -> Unit = {}
    override fun observeHistory(deviceId: String, sensorId: String, start: Long, end: Long, onResult: (Result<List<Reading>>) -> Unit): () -> Unit {
        historyStart = start
        historyEnd = end
        historyCallback = onResult
        return { cancelledHistory++ }
    }
    override fun renameSensor(deviceId: String, sensorId: String, name: String, onResult: (Result<Unit>) -> Unit) = onResult(Result.success(Unit))
}

class SensorViewModelTest {
    @Test fun homeRemovesReadingWhenSensorDisappears() {
        val repo = FakeSensorRepository()
        val model = HomeViewModel(repo)
        val key = SensorKey("device", "temperature")
        repo.devicesCallback(Result.success(listOf(Device("device", listOf(Sensor("temperature", "Temperatura", "C"))))))
        repo.readingCallbacks.getValue(key)(Result.success(Reading("one", 1000, 22.0)))
        assertEquals(22.0, model.state.value.readings.getValue(key).reading!!.value, 0.0)
        repo.devicesCallback(Result.success(emptyList()))
        assertTrue(model.state.value.readings.isEmpty())
        assertEquals(1, repo.cancelledReadings)
    }

    @Test fun changingRangeCancelsPreviousQueryAndUpdatesState() {
        val repo = FakeSensorRepository()
        val now = 10_000_000_000L
        val model = DetailsViewModel(repo) { now }
        model.open("device", "voltage")
        repo.historyCallback(Result.success(listOf(Reading("one", 1000, 12.0))))
        assertEquals(1, model.state.value.readings!!.size)
        model.selectRange(HistoryRange.HOUR)
        assertEquals(1, repo.cancelledHistory)
        assertEquals(now - HistoryRange.HOUR.duration, repo.historyStart)
        assertEquals(now, repo.historyEnd)
        assertNull(model.state.value.readings)
        repo.historyCallback(Result.failure(IllegalStateException("zabrana")))
        assertEquals("zabrana", model.state.value.historyError)
    }
}
