package com.fikriardyant.macchanger.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fikriardyant.macchanger.data.AndroidCompatibilityChecker
import com.fikriardyant.macchanger.data.MacApplyResult
import com.fikriardyant.macchanger.data.MacSpooferRepository
import com.fikriardyant.macchanger.data.ProfileRepository
import com.fikriardyant.macchanger.data.SettingsRepository
import com.fikriardyant.macchanger.core.CompatibilityReport
import com.fikriardyant.macchanger.core.MacAddress
import com.fikriardyant.macchanger.core.MacProfile
import com.fikriardyant.macchanger.core.NetworkInterfaceInfo
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MainUiState(
    val interfaces: List<NetworkInterfaceInfo> = emptyList(),
    val draftMacs: Map<String, String> = emptyMap(),
    val profiles: List<MacProfile> = emptyList(),
    val compatibilityReport: CompatibilityReport? = null,
    val wifiOnly: Boolean = true,
    val restoreOnBoot: Boolean = false,
    val isLoadingInterfaces: Boolean = false,
    val isCheckingCompatibility: Boolean = false,
    val isApplyingMac: Boolean = false,
    val interfaceError: String? = null
)

private data class InternalState(
    val interfaces: List<NetworkInterfaceInfo> = emptyList(),
    val draftMacs: Map<String, String> = emptyMap(),
    val compatibilityReport: CompatibilityReport? = null,
    val isLoadingInterfaces: Boolean = false,
    val isCheckingCompatibility: Boolean = false,
    val isApplyingMac: Boolean = false,
    val interfaceError: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val spooferRepo = MacSpooferRepository()
    private val profileRepo = ProfileRepository(application)
    private val settingsRepo = SettingsRepository(application)
    private val compatibilityChecker = AndroidCompatibilityChecker(application)

    private val internalState = MutableStateFlow(InternalState())
    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val uiState: StateFlow<MainUiState> = combine(
        internalState,
        profileRepo.profiles,
        settingsRepo.wifiOnly,
        settingsRepo.restoreOnBoot
    ) { internal, profiles, wifiOnly, restoreOnBoot ->
        MainUiState(
            interfaces = internal.interfaces,
            draftMacs = internal.draftMacs,
            profiles = profiles,
            compatibilityReport = internal.compatibilityReport,
            wifiOnly = wifiOnly,
            restoreOnBoot = restoreOnBoot,
            isLoadingInterfaces = internal.isLoadingInterfaces,
            isCheckingCompatibility = internal.isCheckingCompatibility,
            isApplyingMac = internal.isApplyingMac,
            interfaceError = internal.interfaceError
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MainUiState()
    )

    init {
        refreshInterfaces()
        runCompatibilityCheck()
    }

    fun refreshInterfaces() {
        viewModelScope.launch {
            internalState.value = internalState.value.copy(
                isLoadingInterfaces = true,
                interfaceError = null
            )
            val wifiOnly = settingsRepo.wifiOnly.first()
            spooferRepo.loadInterfaces(wifiOnly)
                .onSuccess { list ->
                    val updatedDrafts = internalState.value.draftMacs.toMutableMap()
                    for (iface in list) {
                        updatedDrafts.putIfAbsent(iface.name, MacAddress.generateRandom())
                    }
                    internalState.value = internalState.value.copy(
                        interfaces = list,
                        draftMacs = updatedDrafts,
                        isLoadingInterfaces = false
                    )
                }
                .onFailure { err ->
                    internalState.value = internalState.value.copy(
                        isLoadingInterfaces = false,
                        interfaceError = err.message ?: "Failed to load network interfaces"
                    )
                }
        }
    }

    fun updateDraftMac(interfaceName: String, value: String) {
        val updated = internalState.value.draftMacs.toMutableMap()
        updated[interfaceName] = value.uppercase()
        internalState.value = internalState.value.copy(draftMacs = updated)
    }

    fun randomizeDraftMac(interfaceName: String) {
        updateDraftMac(interfaceName, MacAddress.generateRandom())
    }

    fun applyMac(interfaceName: String, macAddress: String) {
        viewModelScope.launch {
            internalState.value = internalState.value.copy(isApplyingMac = true)
            when (val result = spooferRepo.applyMac(interfaceName, macAddress)) {
                is MacApplyResult.Success -> {
                    settingsRepo.saveLastApplied(interfaceName, result.appliedMac)
                    _events.tryEmit("MAC applied to $interfaceName: ${result.appliedMac}")
                }
                is MacApplyResult.RevertedByAndroid -> {
                    _events.tryEmit(
                        "Android reverted $interfaceName to ${result.actualMac}. Check MACsposed/Libresposed in Settings."
                    )
                }
                is MacApplyResult.Error -> {
                    _events.tryEmit("Failed to set MAC: ${result.message}")
                }
            }
            internalState.value = internalState.value.copy(isApplyingMac = false)
            refreshInterfaces()
        }
    }

    fun saveProfile(id: String?, name: String, interfaceName: String, macAddress: String) {
        viewModelScope.launch {
            profileRepo.saveProfile(id, name, interfaceName, macAddress)
                .onSuccess { saved ->
                    _events.tryEmit("Saved profile '${saved.name}'")
                }
                .onFailure { err ->
                    _events.tryEmit(err.message ?: "Could not save profile")
                }
        }
    }

    fun deleteProfile(profile: MacProfile) {
        viewModelScope.launch {
            profileRepo.deleteProfile(profile.id)
            _events.tryEmit("Deleted profile '${profile.name}'")
        }
    }

    fun runCompatibilityCheck() {
        viewModelScope.launch {
            internalState.value = internalState.value.copy(isCheckingCompatibility = true)
            val report = compatibilityChecker.runDiagnostics()
            internalState.value = internalState.value.copy(
                compatibilityReport = report,
                isCheckingCompatibility = false
            )
        }
    }

    fun setWifiOnly(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setWifiOnly(enabled)
            refreshInterfaces()
        }
    }

    fun setRestoreOnBoot(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setRestoreOnBoot(enabled)
        }
    }
}
