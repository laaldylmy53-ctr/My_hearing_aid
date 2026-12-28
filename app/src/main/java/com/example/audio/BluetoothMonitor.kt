package com.example.audio

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import androidx.core.content.ContextCompat

/**
 * Discovers connected and paired Bluetooth audio devices and queries battery percentage
 * when reported by the headset over HFP/system Bluetooth stack.
 */
class BluetoothMonitor(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter

    fun hasConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun isBluetoothEnabled(): Boolean = runCatching {
        bluetoothAdapter?.isEnabled == true
    }.getOrDefault(false)

    @SuppressLint("MissingPermission")
    fun getConnectedAudioDevice(): BluetoothAudioDevice? {
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val btOutput = outputs.firstOrNull { info ->
            when (info.type) {
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> true
                else -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    info.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                        info.type == AudioDeviceInfo.TYPE_BLE_SPEAKER
                } else false
            }
        } ?: return null

        val outputName = btOutput.productName?.toString()?.takeIf { it.isNotBlank() } ?: "سماعة بلوتوث"
        val connectionLabel = when (btOutput.type) {
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth A2DP"
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth Calls"
            else -> "LE Audio"
        }

        if (!hasConnectPermission()) {
            return BluetoothAudioDevice(
                key = "bt_name_${outputName.lowercase()}",
                name = outputName,
                address = null,
                batteryPercent = null,
                isConnected = true,
                connectionTypeLabel = connectionLabel
            )
        }

        val matchedDevice = runCatching {
            bluetoothAdapter?.bondedDevices?.firstOrNull { dev ->
                val devName = dev.name
                val devAddr = dev.address
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && btOutput.address.isNotBlank() &&
                    devAddr.equals(btOutput.address, ignoreCase = true)) ||
                    (!devName.isNullOrBlank() && devName.equals(outputName, ignoreCase = true))
            }
        }.getOrNull()

        val finalAddress = matchedDevice?.address ?: if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            btOutput.address.takeIf { it.isNotBlank() }
        } else null

        val finalName = matchedDevice?.name?.takeIf { it.isNotBlank() } ?: outputName
        val battery = matchedDevice?.let { readBatteryLevel(it) }

        return BluetoothAudioDevice(
            key = finalAddress ?: "bt_name_${finalName.lowercase()}",
            name = finalName,
            address = finalAddress,
            batteryPercent = battery,
            isConnected = true,
            connectionTypeLabel = connectionLabel
        )
    }

    @SuppressLint("MissingPermission")
    fun getPairedAudioDevices(): List<BluetoothAudioDevice> {
        val adapter = bluetoothAdapter
        if (!hasConnectPermission() || adapter == null) return emptyList()
        val connectedKey = getConnectedAudioDevice()?.key
        return runCatching {
            adapter.bondedDevices
                .filter { device ->
                    val major = device.bluetoothClass?.majorDeviceClass
                    major == BluetoothClass.Device.Major.AUDIO_VIDEO || major == null
                }
                .map { device ->
                    val name = device.name?.takeIf { it.isNotBlank() } ?: "جهاز بلوتوث"
                    BluetoothAudioDevice(
                        key = device.address ?: "bt_name_${name.lowercase()}",
                        name = name,
                        address = device.address,
                        batteryPercent = readBatteryLevel(device),
                        isConnected = device.address == connectedKey,
                        connectionTypeLabel = "مقترن"
                    )
                }
                .sortedByDescending { it.isConnected }
        }.getOrDefault(emptyList())
    }

    /**
     * Android exposes BluetoothDevice.getBatteryLevel() as a hidden system method on API 27+.
     * Returns 0..100 when available, or null when unsupported/unreported by the headset.
     */
    fun readBatteryLevel(device: BluetoothDevice): Int? {
        return runCatching {
            val method = device.javaClass.getMethod("getBatteryLevel")
            val result = method.invoke(device) as? Int ?: return null
            if (result in 0..100) result else null
        }.getOrNull()
    }
}
