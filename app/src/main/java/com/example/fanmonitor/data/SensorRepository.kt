package com.example.fanmonitor.data

import com.example.fanmonitor.model.Device
import com.example.fanmonitor.model.Reading
import com.example.fanmonitor.model.Sensor
import com.example.fanmonitor.model.parseReading
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.Query
import com.google.firebase.database.ValueEventListener

/** Subscription functions return a cleanup action for the screen lifecycle. */
interface SensorRepository {
    fun observeDevices(onResult: (Result<List<Device>>) -> Unit): () -> Unit
    fun observeLatestReading(deviceId: String, sensorId: String, onResult: (Result<Reading?>) -> Unit): () -> Unit
    fun observeSensor(deviceId: String, sensorId: String, onResult: (Result<Sensor>) -> Unit): () -> Unit
    fun observeHistory(deviceId: String, sensorId: String, start: Long, end: Long, onResult: (Result<List<Reading>>) -> Unit): () -> Unit
    fun renameSensor(deviceId: String, sensorId: String, name: String, onResult: (Result<Unit>) -> Unit)
    fun renameDevice(deviceId: String, name: String, onResult: (Result<Unit>) -> Unit)
}

class FirebaseSensorRepository(private val database: FirebaseDatabase) : SensorRepository {
    override fun observeDevices(onResult: (Result<List<Device>>) -> Unit): () -> Unit =
        observe(database.getReference("devices"), onResult) { snapshot ->
            snapshot.children.mapNotNull { device ->
                val id = device.key ?: return@mapNotNull null
                val sensors = device.child("sensors").children.mapNotNull { sensor ->
                    val sensorId = sensor.key ?: return@mapNotNull null
                    Sensor(sensorId, sensor.child("name").value as? String ?: sensorId,
                        sensor.child("unit").value as? String ?: "")
                }.sortedBy { it.id }
                val name = (device.child("displayName").value as? String)?.takeIf { it.isNotBlank() }
                    ?: (device.child("name").value as? String)?.takeIf { it.isNotBlank() } ?: id
                Device(id, sensors, name)
            }.sortedBy { it.id }
        }

    override fun observeLatestReading(deviceId: String, sensorId: String, onResult: (Result<Reading?>) -> Unit): () -> Unit =
        observe(database.getReference("readings").child(deviceId).child(sensorId)
            .orderByChild("timestamp").limitToLast(1), onResult) { snapshot ->
            snapshot.children.mapNotNull { item ->
                parseReading(item.key ?: return@mapNotNull null, item.child("timestamp").value, item.child("value").value)
            }.lastOrNull()
        }

    override fun observeSensor(deviceId: String, sensorId: String, onResult: (Result<Sensor>) -> Unit): () -> Unit =
        observe(database.getReference("devices").child(deviceId).child("sensors").child(sensorId), onResult) { snapshot ->
            Sensor(sensorId, snapshot.child("name").value as? String ?: sensorId, snapshot.child("unit").value as? String ?: "")
        }

    override fun observeHistory(deviceId: String, sensorId: String, start: Long, end: Long, onResult: (Result<List<Reading>>) -> Unit): () -> Unit =
        observe(database.getReference("readings").child(deviceId).child(sensorId).orderByChild("timestamp")
            .startAt(start.toDouble()).endAt(end.toDouble()), onResult) { snapshot ->
            snapshot.children.mapNotNull { item ->
                parseReading(item.key ?: return@mapNotNull null, item.child("timestamp").value, item.child("value").value)
            }
        }

    override fun renameSensor(deviceId: String, sensorId: String, name: String, onResult: (Result<Unit>) -> Unit) {
        database.getReference("devices").child(deviceId).child("sensors").child(sensorId).child("name")
            .setValue(name).addOnCompleteListener { task ->
                if (task.isSuccessful) onResult(Result.success(Unit))
                else onResult(Result.failure(task.exception ?: IllegalStateException("Spremanje nije uspjelo")))
            }
    }

    override fun renameDevice(deviceId: String, name: String, onResult: (Result<Unit>) -> Unit) {
        database.getReference("devices").child(deviceId).child("displayName")
            .setValue(name).addOnCompleteListener { task ->
                if (task.isSuccessful) onResult(Result.success(Unit))
                else onResult(Result.failure(task.exception ?: IllegalStateException("Spremanje nije uspjelo")))
            }
    }

    private fun <T> observe(query: Query, onResult: (Result<T>) -> Unit, transform: (DataSnapshot) -> T): () -> Unit {
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) { onResult(Result.success(transform(snapshot))) }
            override fun onCancelled(error: DatabaseError) { onResult(Result.failure(error.toException())) }
        }
        query.addValueEventListener(listener)
        return { query.removeEventListener(listener) }
    }
}
