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
    override fun renameDevice(deviceId: String, name: String, onResult: (Result<Unit>) -> Unit) = onResult(Result.success(Unit))
}

class SensorViewModelTest {
    @Test fun deviceSelectionScopesReadingsAndReturningHomeCancelsThem() {
        val repo = FakeSensorRepository()
        val model = HomeViewModel(repo)
        val key = SensorKey("device", "temperature")
        val sensor = Sensor("temperature", "Temperatura", "C")
        val devices = listOf(Device("device", listOf(sensor)), Device("other", listOf(sensor)), Device("empty", emptyList()))
        repo.devicesCallback(Result.success(devices))
        assertEquals(devices, model.state.value.devices)
        assertTrue(repo.readingCallbacks.isEmpty())
        model.showDevice("empty")
        assertTrue(repo.readingCallbacks.isEmpty())
        model.showDevice("device")
        assertEquals(setOf(key), repo.readingCallbacks.keys)
        repo.readingCallbacks.getValue(key)(Result.success(Reading("one", 1000, 22.0)))
        assertEquals(22.0, model.state.value.readings.getValue(key).reading!!.value, 0.0)
        val lateReading = repo.readingCallbacks.getValue(key)
        repo.devicesCallback(Result.success(listOf(Device("device", emptyList()), devices[1])))
        lateReading(Result.success(Reading("two", 2000, 24.0)))
        assertTrue(model.state.value.readings.isEmpty())
        assertEquals(1, repo.cancelledReadings)
        model.showDevice("other")
        assertEquals(setOf(SensorKey("other", "temperature")), repo.readingCallbacks.keys)
        model.showDevice(null)
        assertTrue(repo.readingCallbacks.isEmpty())
        assertTrue(model.state.value.readings.isEmpty())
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

    @Test fun chartAndQueryUseTheFullWindowAtTheTimeOfEachSelection() {
        val repo = FakeSensorRepository()
        var now = 10_000_000_000L
        val model = DetailsViewModel(repo) { now }
        model.open("device", "temperature")
        val hoursByRange = mapOf(HistoryRange.HOUR to 1, HistoryRange.DAY to 24,
            HistoryRange.WEEK to 168, HistoryRange.MONTH to 720)
        for ((range, hours) in hoursByRange) {
            val previousCallback = repo.historyCallback
            now += 60_000
            model.selectRange(range)
            assertEquals(now - hours * 3_600_000L, repo.historyStart)
            assertEquals(now, repo.historyEnd)
            assertEquals(repo.historyStart, model.state.value.rangeStart)
            assertEquals(repo.historyEnd, model.state.value.rangeEnd)
            previousCallback(Result.success(emptyList()))
            assertNull(model.state.value.readings)
        }
    }
}
