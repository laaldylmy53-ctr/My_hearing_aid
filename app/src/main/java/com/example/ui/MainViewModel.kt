package com.example.ui

import android.app.Application
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.SadaApplication
import com.example.audio.AudioEngineStatus
import com.example.audio.BluetoothAudioDevice
import com.example.audio.EqBandUi
import com.example.audio.EqPreset
import com.example.audio.StereoTestTonePlayer
import com.example.audio.defaultEqBands
import com.example.data.local.AppSettings
import com.example.data.local.HeadphoneProfile
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MainTab { CONTROL, DEVICES, SETTINGS }

data class MainUiState(
    val selectedTab: MainTab = MainTab.CONTROL,
    val hasBluetoothPermission: Boolean = false,
    val isBluetoothEnabled: Boolean = false,
    val connectedDevice: BluetoothAudioDevice? = null,
    val pairedDevices: List<BluetoothAudioDevice> = emptyList(),
    val volumePercent: Int = 50,
    val lastNonZeroVolume: Int = 50,
    val selectedPreset: EqPreset = EqPreset.FLAT,
    val bands: List<EqBandUi> = defaultEqBands(),
    val bassBoostStrength: Int = 0,
    val speechClarityEnabled: Boolean = false,
    val limiterEnabled: Boolean = true,
    val balance: Float = 0f,
    val engineStatus: AudioEngineStatus = AudioEngineStatus(),
    val isPlayingTestTone: Boolean = false,
    val pendingUnsafeVolume: Int? = null,
    val unsafeWarningAcknowledgedForSession: Boolean = false,
    val profileSyncedLabel: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as SadaApplication
    private val audioController = app.audioController
    private val bluetoothMonitor = app.bluetoothMonitor
    private val profileRepository = app.profileRepository
    private val userPreferences = app.userPreferences
    private val testTonePlayer = StereoTestTonePlayer()
    private val audioManager = application.getSystemService(AudioManager::class.java)

    val settings: StateFlow<AppSettings> = userPreferences.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AppSettings()
    )

    val savedProfiles: StateFlow<List<HeadphoneProfile>> = profileRepository.allProfiles.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _uiState = MutableStateFlow(
        MainUiState(
            hasBluetoothPermission = bluetoothMonitor.hasConnectPermission(),
            isBluetoothEnabled = bluetoothMonitor.isBluetoothEnabled(),
            volumePercent = audioController.getVolumePercent(),
            lastNonZeroVolume = audioController.getVolumePercent().takeIf { it > 0 } ?: 50,
            bands = audioController.getBands(),
            engineStatus = audioController.getStatus()
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _snackbar = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbar = _snackbar.asSharedFlow()

    private var saveJob: Job? = null
    private var lastAppliedDeviceKey: String? = null

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshDevices(autoApplyIfNew = true)
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshDevices(autoApplyIfNew = false)
        }
    }

    init {
        audioManager.registerAudioDeviceCallback(deviceCallback, Handler(Looper.getMainLooper()))
        refreshDevices(autoApplyIfNew = true)
    }

    fun selectTab(tab: MainTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun onBluetoothPermissionResult(granted: Boolean) {
        _uiState.update { it.copy(hasBluetoothPermission = granted) }
        refreshDevices(autoApplyIfNew = true)
        if (granted) {
            _snackbar.tryEmit("تم منح صلاحية البلوتوث واكتشاف السماعات")
        }
    }

    fun refreshDevices(autoApplyIfNew: Boolean = false) {
        viewModelScope.launch {
            val hasPerm = bluetoothMonitor.hasConnectPermission()
            val btEnabled = bluetoothMonitor.isBluetoothEnabled()
            val connected = bluetoothMonitor.getConnectedAudioDevice()
            val paired = if (hasPerm) bluetoothMonitor.getPairedAudioDevices() else emptyList()
            val currentVol = audioController.getVolumePercent()

            _uiState.update { state ->
                state.copy(
                    hasBluetoothPermission = hasPerm,
                    isBluetoothEnabled = btEnabled,
                    connectedDevice = connected,
                    pairedDevices = paired,
                    volumePercent = currentVol,
                    lastNonZeroVolume = if (currentVol > 0) currentVol else state.lastNonZeroVolume
                )
            }

            if (autoApplyIfNew && connected != null && connected.key != lastAppliedDeviceKey) {
                lastAppliedDeviceKey = connected.key
                val appPrefs = userPreferences.settings.first()
                val existing = profileRepository.getProfileOnce(connected.key)
                if (existing != null && appPrefs.autoApplyOnConnect && existing.autoApply) {
                    applyProfileInternal(existing, announce = true)
                }
            } else if (connected == null) {
                lastAppliedDeviceKey = null
            }
        }
    }

    fun syncVolumeFromSystem() {
        val currentVol = audioController.getVolumePercent()
        _uiState.update { state ->
            state.copy(
                volumePercent = currentVol,
                lastNonZeroVolume = if (currentVol > 0) currentVol else state.lastNonZeroVolume
            )
        }
    }

    fun onVolumeSliderChange(percent: Int) {
        val clamped = percent.coerceIn(0, 100)
        val currentSettings = settings.value
        val state = _uiState.value

        if (currentSettings.hearingWarningEnabled &&
            !state.unsafeWarningAcknowledgedForSession &&
            clamped > currentSettings.safeVolumeThreshold &&
            state.volumePercent <= currentSettings.safeVolumeThreshold
        ) {
            _uiState.update { it.copy(pendingUnsafeVolume = clamped) }
            return
        }

        applyVolumeNow(clamped)
    }

    fun confirmUnsafeVolume() {
        val target = _uiState.value.pendingUnsafeVolume ?: return
        _uiState.update {
            it.copy(
                pendingUnsafeVolume = null,
                unsafeWarningAcknowledgedForSession = true
            )
        }
        applyVolumeNow(target)
    }

    fun dismissUnsafeVolume() {
        _uiState.update { it.copy(pendingUnsafeVolume = null) }
    }

    fun stepVolume(deltaSteps: Int) {
        val currentVol = audioController.getVolumePercent()
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val predictedPercent = (((currentVol / 100f) * maxVol + deltaSteps) / maxVol * 100f)
            .toInt().coerceIn(0, 100)
        val currentSettings = settings.value
        val state = _uiState.value

        if (deltaSteps > 0 &&
            currentSettings.hearingWarningEnabled &&
            !state.unsafeWarningAcknowledgedForSession &&
            predictedPercent > currentSettings.safeVolumeThreshold &&
            state.volumePercent <= currentSettings.safeVolumeThreshold
        ) {
            _uiState.update { it.copy(pendingUnsafeVolume = predictedPercent) }
            return
        }

        val updated = audioController.adjustVolumeStep(deltaSteps)
        _uiState.update {
            it.copy(
                volumePercent = updated,
                lastNonZeroVolume = if (updated > 0) updated else it.lastNonZeroVolume
            )
        }
        scheduleAutoSave()
    }

    fun toggleMute() {
        val state = _uiState.value
        val target = if (state.volumePercent > 0) 0 else state.lastNonZeroVolume.coerceAtLeast(20)
        applyVolumeNow(target)
    }

    private fun applyVolumeNow(percent: Int) {
        audioController.setVolumePercent(percent)
        val actual = audioController.getVolumePercent()
        _uiState.update {
            it.copy(
                volumePercent = actual,
                lastNonZeroVolume = if (actual > 0) actual else it.lastNonZeroVolume
            )
        }
        scheduleAutoSave()
    }

    fun selectPreset(preset: EqPreset) {
        val updatedBands = audioController.setAllBandsDb(preset.defaultBandsDb)
        audioController.setBassBoost(preset.defaultBassBoost)
        audioController.setSpeechClarity(preset.speechClarity)
        _uiState.update {
            it.copy(
                selectedPreset = preset,
                bands = updatedBands,
                bassBoostStrength = preset.defaultBassBoost,
                speechClarityEnabled = preset.speechClarity
            )
        }
        scheduleAutoSave()
    }

    fun setBandLevelDb(bandIndex: Int, levelDb: Float) {
        val updatedBands = audioController.setBandLevelDb(bandIndex, levelDb)
        _uiState.update {
            it.copy(
                selectedPreset = EqPreset.CUSTOM,
                bands = updatedBands
            )
        }
        scheduleAutoSave()
    }

    fun setBassBoostStrength(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        audioController.setBassBoost(clamped)
        _uiState.update { it.copy(bassBoostStrength = clamped) }
        scheduleAutoSave()
    }

    fun setSpeechClarityEnabled(enabled: Boolean) {
        audioController.setSpeechClarity(enabled)
        _uiState.update { it.copy(speechClarityEnabled = enabled) }
        scheduleAutoSave()
    }

    fun setLimiterEnabled(enabled: Boolean) {
        audioController.setLimiterEnabled(enabled)
        _uiState.update { it.copy(limiterEnabled = enabled) }
        scheduleAutoSave()
    }

    fun setBalance(balance: Float) {
        val clamped = balance.coerceIn(-1f, 1f)
        _uiState.update { it.copy(balance = clamped) }
        scheduleAutoSave()
    }

    fun playTestTone(channel: StereoTestTonePlayer.Channel = StereoTestTonePlayer.Channel.BOTH) {
        if (_uiState.value.isPlayingTestTone) return
        val currentBalance = _uiState.value.balance
        viewModelScope.launch {
            _uiState.update { it.copy(isPlayingTestTone = true) }
            testTonePlayer.playTone(balance = currentBalance, forceChannel = channel)
            _uiState.update { it.copy(isPlayingTestTone = false) }
        }
    }

    fun saveCurrentProfileNow(customName: String? = null) {
        viewModelScope.launch {
            val state = _uiState.value
            val key = state.connectedDevice?.key ?: DEFAULT_PROFILE_KEY
            val name = customName?.takeIf { it.isNotBlank() }
                ?: state.connectedDevice?.name
                ?: "الإعداد الافتراضي"
            val profile = HeadphoneProfile(
                deviceKey = key,
                deviceName = name,
                presetId = state.selectedPreset.id,
                bandLevelsCsv = HeadphoneProfile.encodeBandLevels(state.bands.map { it.levelDb }),
                bassBoostStrength = state.bassBoostStrength,
                speechClarityEnabled = state.speechClarityEnabled,
                limiterEnabled = state.limiterEnabled,
                volumePercent = state.volumePercent,
                balance = state.balance,
                autoApply = true,
                lastConnectedAt = System.currentTimeMillis()
            )
            profileRepository.saveProfile(profile)
            _uiState.update { it.copy(profileSyncedLabel = name) }
            _snackbar.tryEmit("تم حفظ إعدادات «$name» بنجاح")
        }
    }

    fun applyProfile(profile: HeadphoneProfile) {
        viewModelScope.launch {
            applyProfileInternal(profile, announce = true)
        }
    }

    private suspend fun applyProfileInternal(profile: HeadphoneProfile, announce: Boolean) {
        audioController.applyProfile(profile)
        val preset = EqPreset.fromId(profile.presetId)
        _uiState.update {
            it.copy(
                selectedPreset = preset,
                bands = audioController.getBands(),
                bassBoostStrength = profile.bassBoostStrength,
                speechClarityEnabled = profile.speechClarityEnabled,
                limiterEnabled = profile.limiterEnabled,
                volumePercent = audioController.getVolumePercent(),
                balance = profile.balance,
                profileSyncedLabel = profile.deviceName
            )
        }
        profileRepository.saveProfile(profile.copy(lastConnectedAt = System.currentTimeMillis()))
        if (announce) {
            _snackbar.tryEmit("تم تطبيق إعدادات «${profile.deviceName}» تلقائياً")
        }
    }

    fun toggleProfileAutoApply(deviceKey: String, enabled: Boolean) {
        viewModelScope.launch {
            profileRepository.setAutoApply(deviceKey, enabled)
        }
    }

    fun deleteProfile(profile: HeadphoneProfile) {
        viewModelScope.launch {
            profileRepository.deleteProfile(profile.deviceKey)
            _snackbar.tryEmit("تم حذف ملف «${profile.deviceName}»")
        }
    }

    fun toggleDarkTheme() {
        viewModelScope.launch {
            userPreferences.setDarkTheme(!settings.value.isDarkTheme)
        }
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch { userPreferences.setDarkTheme(enabled) }
    }

    fun setSafeVolumeThreshold(threshold: Int) {
        viewModelScope.launch {
            userPreferences.setSafeVolumeThreshold(threshold)
            _uiState.update { it.copy(unsafeWarningAcknowledgedForSession = false) }
        }
    }

    fun setAutoApplyOnConnect(enabled: Boolean) {
        viewModelScope.launch { userPreferences.setAutoApplyOnConnect(enabled) }
    }

    fun setHearingWarningEnabled(enabled: Boolean) {
        viewModelScope.launch { userPreferences.setHearingWarningEnabled(enabled) }
    }

    fun retryAttachEffects() {
        val status = audioController.attachEffects()
        _uiState.update {
            it.copy(
                engineStatus = status,
                bands = audioController.getBands()
            )
        }
        _snackbar.tryEmit(status.statusNote)
    }

    private fun scheduleAutoSave() {
        val device = _uiState.value.connectedDevice ?: return
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(500)
            val state = _uiState.value
            val profile = HeadphoneProfile(
                deviceKey = device.key,
                deviceName = device.name,
                presetId = state.selectedPreset.id,
                bandLevelsCsv = HeadphoneProfile.encodeBandLevels(state.bands.map { it.levelDb }),
                bassBoostStrength = state.bassBoostStrength,
                speechClarityEnabled = state.speechClarityEnabled,
                limiterEnabled = state.limiterEnabled,
                volumePercent = state.volumePercent,
                balance = state.balance,
                autoApply = true,
                lastConnectedAt = System.currentTimeMillis()
            )
            profileRepository.saveProfile(profile)
            _uiState.update { it.copy(profileSyncedLabel = device.name) }
        }
    }

    override fun onCleared() {
        super.onCleared()
        runCatching { audioManager.unregisterAudioDeviceCallback(deviceCallback) }
    }

    companion object {
        const val DEFAULT_PROFILE_KEY = "default_headphones_profile"
    }
}
