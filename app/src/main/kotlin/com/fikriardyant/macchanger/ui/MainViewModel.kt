package com.fikriardyant.macchanger.ui

import android.app.Application
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fikriardyant.macchanger.R
import com.fikriardyant.macchanger.data.AndroidCompatibilityChecker
import com.fikriardyant.macchanger.data.AppLocaleStore
import com.fikriardyant.macchanger.data.DeviceDatabaseIO
import com.fikriardyant.macchanger.data.SpeedTestClient
import com.fikriardyant.macchanger.data.MacApplyResult
import com.fikriardyant.macchanger.data.MacSpooferRepository
import com.fikriardyant.macchanger.data.ProfileRepository
import com.fikriardyant.macchanger.data.SettingsRepository
import com.fikriardyant.macchanger.core.CompatibilityReport
import com.fikriardyant.macchanger.core.DeviceProfileMapper
import com.fikriardyant.macchanger.core.MacAddress
import com.fikriardyant.macchanger.core.MacProfile
import com.fikriardyant.macchanger.core.NetworkInterfaceInfo
import com.fikriardyant.macchanger.core.SpeedMath
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A localizable snackbar message: a string resource plus format args. */
data class UiEvent(
    @StringRes val messageRes: Int,
    val args: List<Any> = emptyList()
)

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
    val isImportExportBusy: Boolean = false,
    val appLanguageCode: String = "",
    val pingStats: SpeedMath.PingStats? = null,
    val downloadMbps: Double? = null,
    val uploadMbps: Double? = null,
    val downloadLiveMbps: Double = 0.0,
    val uploadLiveMbps: Double = 0.0,
    val isSpeedTesting: Boolean = false,
    val interfaceError: String? = null
)

private data class InternalState(
    val interfaces: List<NetworkInterfaceInfo> = emptyList(),
    val draftMacs: Map<String, String> = emptyMap(),
    val compatibilityReport: CompatibilityReport? = null,
    val isLoadingInterfaces: Boolean = false,
    val isCheckingCompatibility: Boolean = false,
    val isApplyingMac: Boolean = false,
    val isImportExportBusy: Boolean = false,
    val appLanguageCode: String = "",
    val pingStats: SpeedMath.PingStats? = null,
    val downloadMbps: Double? = null,
    val uploadMbps: Double? = null,
    val downloadLiveMbps: Double = 0.0,
    val uploadLiveMbps: Double = 0.0,
    val isSpeedTesting: Boolean = false,
    val interfaceError: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val spooferRepo = MacSpooferRepository()
    private val profileRepo = ProfileRepository(application)
    private val settingsRepo = SettingsRepository(application)
    private val compatibilityChecker = AndroidCompatibilityChecker(application)

    private val internalState = MutableStateFlow(
        InternalState(appLanguageCode = AppLocaleStore.get(application))
    )
    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private var speedJob: Job? = null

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
            isImportExportBusy = internal.isImportExportBusy,
            appLanguageCode = internal.appLanguageCode,
            pingStats = internal.pingStats,
            downloadMbps = internal.downloadMbps,
            uploadMbps = internal.uploadMbps,
            downloadLiveMbps = internal.downloadLiveMbps,
            uploadLiveMbps = internal.uploadLiveMbps,
            isSpeedTesting = internal.isSpeedTesting,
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
                    _events.tryEmit(UiEvent(R.string.msg_mac_applied, listOf(interfaceName, result.appliedMac)))
                }
                is MacApplyResult.RevertedByAndroid -> {
                    _events.tryEmit(
                        UiEvent(R.string.msg_mac_reverted, listOf(interfaceName, result.actualMac))
                    )
                }
                is MacApplyResult.Error -> {
                    _events.tryEmit(UiEvent(R.string.msg_mac_failed, listOf(result.message)))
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
                    _events.tryEmit(UiEvent(R.string.msg_profile_saved, listOf(saved.name)))
                }
                .onFailure { err ->
                    _events.tryEmit(err.message?.let { UiEvent(R.string.msg_error_detail, listOf(it)) } ?: UiEvent(R.string.msg_profile_save_failed))
                }
        }
    }

    fun deleteProfile(profile: MacProfile) {
        viewModelScope.launch {
            profileRepo.deleteProfile(profile.id)
            _events.tryEmit(UiEvent(R.string.msg_profile_deleted, listOf(profile.name)))
        }
    }

    /**
     * Imports passed devices from a desktop `.db` picked via the system file
     * picker. The picker grants temporary read access to that single file,
     * so no storage permission is needed. Profiles are saved in one
     * DataStore transaction before the success count is shown.
     */
    fun importFromUri(uri: Uri) {
        viewModelScope.launch {
            internalState.value = internalState.value.copy(isImportExportBusy = true)
            try {
                val readResult = withContext(Dispatchers.IO) {
                    DeviceDatabaseIO.readDevices(getApplication(), uri)
                }
                readResult.fold(
                    onSuccess = { read ->
                        val interfaceName =
                            internalState.value.interfaces.firstOrNull()?.name ?: "wlan0"
                        val existingMacs = profileRepo.profiles.first().map { it.macAddress }
                        val outcome = DeviceProfileMapper.buildProfiles(
                            rows = read.rows,
                            passedMacs = read.passedMacs,
                            existingMacs = existingMacs.toSet(),
                            interfaceName = interfaceName
                        )
                        val added = profileRepo.importProfiles(outcome.profiles)
                        val duplicates =
                            outcome.skippedDuplicateMac + (outcome.profiles.size - added)
                        _events.tryEmit(
                            UiEvent(
                                R.string.msg_import_success,
                                listOf(
                                    added,
                                    duplicates,
                                    outcome.skippedInvalidMac,
                                    outcome.skippedNotPassed
                                )
                            )
                        )
                    },
                    onFailure = { err ->
                        _events.tryEmit(
                            UiEvent(R.string.msg_import_failed, listOf(err.message ?: ""))
                        )
                    }
                )
            } finally {
                internalState.value = internalState.value.copy(isImportExportBusy = false)
            }
        }
    }

    /** Exports all saved profiles to a desktop-compatible `.db` chosen via CreateDocument. */
    fun exportToUri(uri: Uri) {
        viewModelScope.launch {
            internalState.value = internalState.value.copy(isImportExportBusy = true)
            try {
                val profiles = profileRepo.profiles.first()
                if (profiles.isEmpty()) {
                    _events.tryEmit(UiEvent(R.string.msg_export_none))
                    return@launch
                }
                val result = withContext(Dispatchers.IO) {
                    DeviceDatabaseIO.writeDevices(getApplication(), uri, profiles)
                }
                result.fold(
                    onSuccess = { count -> _events.tryEmit(UiEvent(R.string.msg_export_success, listOf(count))) },
                    onFailure = { err ->
                        _events.tryEmit(
                            UiEvent(R.string.msg_export_failed, listOf(err.message ?: ""))
                        )
                    }
                )
            } finally {
                internalState.value = internalState.value.copy(isImportExportBusy = false)
            }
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

    /** Runs ping → download → upload sequentially, updating live speeds. */
    fun runSpeedTest() {
        if (speedJob?.isActive == true) return
        speedJob = viewModelScope.launch {
            internalState.value = internalState.value.copy(
                pingStats = null,
                downloadMbps = null,
                uploadMbps = null,
                downloadLiveMbps = 0.0,
                uploadLiveMbps = 0.0,
                isSpeedTesting = true
            )
            try {
                val ping = withContext(Dispatchers.IO) { SpeedTestClient.ping() }
                internalState.value = internalState.value.copy(pingStats = ping)

                val download = withContext(Dispatchers.IO) {
                    SpeedTestClient.download { live ->
                        internalState.value =
                            internalState.value.copy(downloadLiveMbps = live)
                    }
                }
                internalState.value = internalState.value.copy(
                    downloadMbps = download,
                    downloadLiveMbps = download
                )

                val upload = withContext(Dispatchers.IO) {
                    SpeedTestClient.upload { live ->
                        internalState.value =
                            internalState.value.copy(uploadLiveMbps = live)
                    }
                }
                internalState.value = internalState.value.copy(
                    uploadMbps = upload,
                    uploadLiveMbps = upload
                )
                _events.tryEmit(UiEvent(R.string.msg_speed_done))
            } catch (e: CancellationException) {
                _events.tryEmit(UiEvent(R.string.msg_speed_cancelled))
                throw e
            } catch (e: Exception) {
                _events.tryEmit(
                    UiEvent(R.string.msg_speed_failed, listOf(e.message ?: ""))
                )
            } finally {
                internalState.value = internalState.value.copy(isSpeedTesting = false)
            }
        }
    }

    fun cancelSpeedTest() {
        speedJob?.cancel()
    }

    /** Persists the in-app language; the Activity recreates itself to apply it. */
    fun setAppLanguage(code: String) {
        AppLocaleStore.set(getApplication(), code)
        internalState.value = internalState.value.copy(appLanguageCode = code)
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
