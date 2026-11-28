package com.example.fanmonitor.screens.details

import androidx.lifecycle.ViewModel
import com.example.fanmonitor.data.FirebaseSensorRepository
import com.example.fanmonitor.data.SensorRepository
import com.example.fanmonitor.model.Reading
import com.example.fanmonitor.model.Sensor
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class HistoryRange(val label: String, val duration: Long) {
    HOUR("1 h", 60L * 60 * 1000), DAY("24 h", 24L * 60 * 60 * 1000),
    WEEK("7 dana", 7L * 24 * 60 * 60 * 1000), MONTH("30 dana", 30L * 24 * 60 * 60 * 1000)
}

data class DetailsUiState(val sensor: Sensor? = null, val range: HistoryRange = HistoryRange.DAY,
    val rangeEnd: Long = 0L, val readings: List<Reading>? = null, val sensorError: String? = null, val historyError: String? = null,
    val latest: Reading? = null, val latestLoading: Boolean = true, val latestError: String? = null) {
    val rangeStart: Long get() = rangeEnd - range.duration
}

class DetailsViewModel(private val repository: SensorRepository, private val clock: () -> Long = System::currentTimeMillis) : ViewModel() {
    constructor() : this(FirebaseSensorRepository(FirebaseDatabase.getInstance()))
    private val _state = MutableStateFlow(DetailsUiState())
    val state = _state.asStateFlow()
    private var deviceId: String? = null
    private var sensorId: String? = null
    private var sensorSubscription: (() -> Unit)? = null
    private var historySubscription: (() -> Unit)? = null
    private var latestSubscription: (() -> Unit)? = null
    private var historyRequest = 0L

    fun open(deviceId: String, sensorId: String) {
        if (this.deviceId == deviceId && this.sensorId == sensorId) return
        sensorSubscription?.invoke()
        latestSubscription?.invoke()
        this.deviceId = deviceId
        this.sensorId = sensorId
        _state.value = DetailsUiState(sensor = Sensor(sensorId, sensorId, ""))
        sensorSubscription = repository.observeSensor(deviceId, sensorId) { result ->
            result.onSuccess { sensor -> _state.update { it.copy(sensor = sensor, sensorError = null) } }
                .onFailure { failure -> _state.update { it.copy(sensorError = failure.localizedMessage ?: "Nepoznata pogreška") } }
        }
        latestSubscription = repository.observeLatestReading(deviceId, sensorId) { result ->
            if (this.deviceId != deviceId || this.sensorId != sensorId) return@observeLatestReading
            result.onSuccess { reading -> _state.update { it.copy(latest = reading, latestLoading = false, latestError = null) } }
                .onFailure { failure -> _state.update { it.copy(latest = null, latestLoading = false, latestError = failure.localizedMessage ?: "Nepoznata pogreška") } }
        }
        selectRange(HistoryRange.DAY)
    }

    fun renameSensor(name: String, onResult: (Result<Unit>) -> Unit) {
        val device = deviceId ?: return
        val sensor = sensorId ?: return
        repository.renameSensor(device, sensor, name, onResult)
    }

    fun selectRange(range: HistoryRange) {
        val device = deviceId ?: return
        val sensor = sensorId ?: return
        val request = ++historyRequest
        historySubscription?.invoke()
        val selection = _state.value.copy(range = range, rangeEnd = clock(), readings = null, historyError = null)
        _state.value = selection
        historySubscription = repository.observeHistory(device, sensor, selection.rangeStart, selection.rangeEnd) { result ->
            if (request != historyRequest) return@observeHistory
            result.onSuccess { readings -> _state.update { it.copy(readings = readings, historyError = null) } }
                .onFailure { failure -> _state.update { it.copy(historyError = failure.localizedMessage ?: "Nepoznata pogreška") } }
        }
    }

    override fun onCleared() { sensorSubscription?.invoke(); historySubscription?.invoke(); latestSubscription?.invoke() }
}
