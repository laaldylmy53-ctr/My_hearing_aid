package com.example

import android.app.Application
import com.example.audio.AudioController
import com.example.audio.BluetoothMonitor
import com.example.data.local.AppDatabase
import com.example.data.local.ProfileRepository
import com.example.data.local.UserPreferences

class SadaApplication : Application() {
    val database by lazy { AppDatabase.getInstance(this) }
    val profileRepository by lazy { ProfileRepository(database.headphoneProfileDao()) }
    val userPreferences by lazy { UserPreferences(this) }
    val audioController by lazy { AudioController(this) }
    val bluetoothMonitor by lazy { BluetoothMonitor(this) }
}
