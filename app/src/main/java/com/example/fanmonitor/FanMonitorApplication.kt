package com.example.fanmonitor

import android.app.Application
import android.util.Log
import com.google.firebase.FirebaseApp

class FanMonitorApplication: Application() {
    override fun onCreate() {
        super.onCreate()
        val app = checkNotNull(FirebaseApp.initializeApp(this)) { "Firebase configuration is missing" }
        configureEnvironment()
        Log.i("FanMonitor", "Version ${packageManager.getPackageInfo(packageName, 0).versionName}, Firebase project ${app.options.projectId}")
    }
}
