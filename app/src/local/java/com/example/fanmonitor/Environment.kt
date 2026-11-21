package com.example.fanmonitor

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase

internal fun configureEnvironment() {
    FirebaseAuth.getInstance().useEmulator("10.0.2.2", 9099)
    FirebaseDatabase.getInstance().useEmulator("10.0.2.2", 9000)
}
