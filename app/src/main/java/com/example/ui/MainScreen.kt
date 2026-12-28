package com.example.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.components.DeviceHeroCard
import com.example.ui.components.DevicesTabContent
import com.example.ui.components.EnhancementsCard
import com.example.ui.components.EqualizerCard
import com.example.ui.components.HeaderBar
import com.example.ui.components.SettingsTabContent
import com.example.ui.components.VolumeControlCard

@Composable
fun MainScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val savedProfiles by viewModel.savedProfiles.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onBluetoothPermissionResult(granted)
    }

    val requestBluetoothPermission = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            viewModel.onBluetoothPermissionResult(true)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbar.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Return to main control tab on system Back when on secondary tabs
    BackHandler(enabled = uiState.selectedTab != MainTab.CONTROL) {
        viewModel.selectTab(MainTab.CONTROL)
    }

    // Atmospheric radial studio backdrop
    val bgBrush = Brush.verticalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.primary.copy(alpha = if (settings.isDarkTheme) 0.06f else 0.04f),
            MaterialTheme.colorScheme.background
        )
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(bgBrush)) {
        val useNavRail = maxWidth >= 840.dp

        Scaffold(
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = uiState.selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = stringResource(tabLabelRes(tab))
                                    )
                                },
                                label = { Text(stringResource(tabLabelRes(tab))) },
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                    ) {
                        Spacer(Modifier.height(16.dp))
                        MainTab.entries.forEach { tab ->
                            val selected = uiState.selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = stringResource(tabLabelRes(tab))
                                    )
                                },
                                label = { Text(stringResource(tabLabelRes(tab))) },
                                modifier = Modifier.testTag("nav_rail_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 720.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        HeaderBar(
                            isDarkTheme = settings.isDarkTheme,
                            engineStatus = uiState.engineStatus,
                            onRefresh = { viewModel.refreshDevices(autoApplyIfNew = false) },
                            onToggleTheme = { viewModel.toggleDarkTheme() }
                        )

                        AnimatedContent(
                            targetState = uiState.selectedTab,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "tab_content"
                        ) { tab ->
                            when (tab) {
                                MainTab.CONTROL -> {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        DeviceHeroCard(
                                            device = uiState.connectedDevice,
                                            hasPermission = uiState.hasBluetoothPermission,
                                            profileSyncedLabel = uiState.profileSyncedLabel,
                                            onRequestPermission = requestBluetoothPermission,
                                            onOpenBluetoothSettings = {
                                                runCatching {
                                                    context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                                                }
                                            },
                                            onSaveProfile = { viewModel.saveCurrentProfileNow() }
                                        )

                                        VolumeControlCard(
                                            volumePercent = uiState.volumePercent,
                                            safeThreshold = settings.safeVolumeThreshold,
                                            onVolumeChange = { viewModel.onVolumeSliderChange(it) },
                                            onStepVolume = { viewModel.stepVolume(it) },
                                            onToggleMute = { viewModel.toggleMute() }
                                        )

                                        EqualizerCard(
                                            bands = uiState.bands,
                                            selectedPreset = uiState.selectedPreset,
                                            engineAttached = uiState.engineStatus.equalizerAttached,
                                            onSelectPreset = { viewModel.selectPreset(it) },
                                            onBandLevelChange = { index, db ->
                                                viewModel.setBandLevelDb(index, db)
                                            }
                                        )

                                        EnhancementsCard(
                                            speechClarityEnabled = uiState.speechClarityEnabled,
                                            limiterEnabled = uiState.limiterEnabled,
                                            bassBoostStrength = uiState.bassBoostStrength,
                                            balance = uiState.balance,
                                            isPlayingTestTone = uiState.isPlayingTestTone,
                                            limiterSupported = uiState.engineStatus.limiterAttached,
                                            onSpeechClarityChange = { viewModel.setSpeechClarityEnabled(it) },
                                            onLimiterChange = { viewModel.setLimiterEnabled(it) },
                                            onBassBoostChange = { viewModel.setBassBoostStrength(it) },
                                            onBalanceChange = { viewModel.setBalance(it) },
                                            onPlayTestTone = { viewModel.playTestTone(it) },
                                            onOpenSystemBalanceSettings = {
                                                runCatching {
                                                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                                                }
                                            }
                                        )
                                    }
                                }

                                MainTab.DEVICES -> {
                                    DevicesTabContent(
                                        hasPermission = uiState.hasBluetoothPermission,
                                        connectedDevice = uiState.connectedDevice,
                                        pairedDevices = uiState.pairedDevices,
                                        savedProfiles = savedProfiles,
                                        onRequestPermission = requestBluetoothPermission,
                                        onSaveCurrentProfile = { viewModel.saveCurrentProfileNow() },
                                        onApplyProfile = { viewModel.applyProfile(it) },
                                        onToggleAutoApply = { key, enabled ->
                                            viewModel.toggleProfileAutoApply(key, enabled)
                                        },
                                        onDeleteProfile = { viewModel.deleteProfile(it) }
                                    )
                                }

                                MainTab.SETTINGS -> {
                                    SettingsTabContent(
                                        settings = settings,
                                        engineStatus = uiState.engineStatus,
                                        onToggleDarkTheme = { viewModel.setDarkTheme(it) },
                                        onSafeThresholdChange = { viewModel.setSafeVolumeThreshold(it) },
                                        onToggleAutoApply = { viewModel.setAutoApplyOnConnect(it) },
                                        onToggleHearingWarning = { viewModel.setHearingWarningEnabled(it) },
                                        onRetryAttachEffects = { viewModel.retryAttachEffects() }
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                    }
                }
            }
        }
    }

    // Hearing safety confirmation dialog
    val pendingVolume = uiState.pendingUnsafeVolume
    if (pendingVolume != null) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissUnsafeVolume() },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("تنبيه لحماية السمع") },
            text = {
                Text(
                    "أنت على وشك رفع مستوى الصوت إلى $pendingVolume%، وهو أعلى من الحد الآمن (${settings.safeVolumeThreshold}%). الاستماع لفترات طويلة بصوت مرتفع قد يضر بالسمع. هل ترغب في المتابعة؟"
                )
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.confirmUnsafeVolume() },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_unsafe_volume_button")
                ) {
                    Text("رفع الصوت على أي حال")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.dismissUnsafeVolume() },
                    modifier = Modifier.testTag("cancel_unsafe_volume_button")
                ) {
                    Text("إلغاء")
                }
            }
        )
    }
}

private fun tabIcon(tab: MainTab, selected: Boolean) = when (tab) {
    MainTab.CONTROL -> if (selected) Icons.Rounded.Tune else Icons.Outlined.Tune
    MainTab.DEVICES -> if (selected) Icons.Rounded.Headphones else Icons.Outlined.Headphones
    MainTab.SETTINGS -> if (selected) Icons.Rounded.Settings else Icons.Outlined.Settings
}

private fun tabLabelRes(tab: MainTab): Int = when (tab) {
    MainTab.CONTROL -> R.string.nav_control
    MainTab.DEVICES -> R.string.nav_devices
    MainTab.SETTINGS -> R.string.nav_settings
}
