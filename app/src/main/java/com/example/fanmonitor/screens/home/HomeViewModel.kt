package com.example.fanmonitor.screens.home

import androidx.lifecycle.ViewModel
import com.example.fanmonitor.data.FirebaseSensorRepository
import com.example.fanmonitor.data.SensorRepository
import com.example.fanmonitor.model.Device
import com.example.fanmonitor.model.Reading
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class SensorKey(val deviceId: String, val sensorId: String)
data class ReadingState(val loading: Boolean = true, val reading: Reading? = null, val error: String? = null)
data class HomeUiState(val devices: List<Device>? = null, val error: String? = null, val readings: Map<SensorKey, ReadingState> = emptyMap())

class HomeViewModel(private val repository: SensorRepository) : ViewModel() {
    constructor() : this(FirebaseSensorRepository(FirebaseDatabase.getInstance()))
    private val _state = MutableStateFlow(HomeUiState())
    val state = _state.asStateFlow()
    private val readingSubscriptions = mutableMapOf<SensorKey, () -> Unit>()
    private var openDeviceId: String? = null
    private val devicesSubscription = repository.observeDevices { result ->
        result.onSuccess { devices ->
            _state.update { it.copy(devices = devices, error = null) }
            updateSubscriptions(devices)
        }.onFailure { failure ->
            _state.update { HomeUiState(error = failure.localizedMessage ?: "Nepoznata pogreška") }
            updateSubscriptions(emptyList())
        }
    }

    fun showDevice(deviceId: String?) {
        openDeviceId = deviceId
        updateSubscriptions(_state.value.devices.orEmpty())
    }

    private fun updateSubscriptions(devices: List<Device>) {
        val device = devices.find { it.id == openDeviceId }
        val keys = device?.sensors?.map { SensorKey(device.id, it.id) }?.toSet().orEmpty()
        (readingSubscriptions.keys - keys).forEach { key -> readingSubscriptions.remove(key)?.invoke() }
        _state.update { it.copy(readings = it.readings.filterKeys { key -> key in keys }) }
        keys.filter { it !in readingSubscriptions }.forEach { key ->
            _state.update { it.copy(readings = it.readings + (key to ReadingState())) }
            readingSubscriptions[key] = repository.observeLatestReading(key.deviceId, key.sensorId) { result ->
                if (key !in _state.value.readings) return@observeLatestReading
                val readingState = result.fold(
                    onSuccess = { ReadingState(loading = false, reading = it) },
                    onFailure = { ReadingState(loading = false, error = it.localizedMessage ?: "Nepoznata pogreška") }
                )
                _state.update { it.copy(readings = it.readings + (key to readingState)) }
            }
        }
    }

    fun renameSensor(key: SensorKey, name: String, onResult: (Result<Unit>) -> Unit) =
        repository.renameSensor(key.deviceId, key.sensorId, name, onResult)

    fun renameDevice(deviceId: String, name: String, onResult: (Result<Unit>) -> Unit) =
        repository.renameDevice(deviceId, name, onResult)

    override fun onCleared() {
        devicesSubscription()
        readingSubscriptions.values.forEach { it() }
        readingSubscriptions.clear()
    }
}
