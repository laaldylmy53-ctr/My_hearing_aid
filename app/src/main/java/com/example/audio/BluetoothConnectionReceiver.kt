package com.example.audio

import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.data.local.AppDatabase
import com.example.data.local.ProfileRepository
import com.example.data.local.UserPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Automatically applies saved Room audio settings when a known Bluetooth headset connects.
 */
class BluetoothConnectionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val isConnectEvent = when (action) {
            BluetoothDevice.ACTION_ACL_CONNECTED -> true
            BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED -> {
                intent.getIntExtra(BluetoothProfile.EXTRA_STATE, -1) == BluetoothProfile.STATE_CONNECTED
            }
            else -> false
        }
        if (!isConnectEvent) return

        val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }
        val address = runCatching { device?.address }.getOrNull() ?: return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = UserPreferences(context).settings.first()
                if (!prefs.autoApplyOnConnect) return@launch

                val repository = ProfileRepository(AppDatabase.getInstance(context).headphoneProfileDao())
                val savedProfile = repository.getProfileOnce(address) ?: return@launch
                if (!savedProfile.autoApply) return@launch

                val controller = AudioController(context.applicationContext)
                controller.applyProfile(savedProfile)
                repository.saveProfile(savedProfile.copy(lastConnectedAt = System.currentTimeMillis()))
                Log.i(TAG, "Auto-applied profile for ${savedProfile.deviceName}")
            } catch (e: Exception) {
                Log.w(TAG, "Auto-apply failed: ${e.message}")
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "BtConnectionReceiver"
    }
}
