package com.example.fanmonitor.model

data class Sensor(val id: String, val name: String, val unit: String)
data class Device(val id: String, val sensors: List<Sensor>, val name: String = id)
