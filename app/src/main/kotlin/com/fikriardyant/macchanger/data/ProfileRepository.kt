package com.fikriardyant.macchanger.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.fikriardyant.macchanger.core.MacAddress
import com.fikriardyant.macchanger.core.MacProfile
import com.fikriardyant.macchanger.core.MacValidationResult
import com.fikriardyant.macchanger.core.ProfileStoreSerializer
import com.fikriardyant.macchanger.core.ProfileValidator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

val Context.macChangerDataStore: DataStore<Preferences> by preferencesDataStore(name = "mac_changer_prefs")

class ProfileRepository(private val context: Context) {
    private val profilesKey = stringPreferencesKey("profiles_json")

    val profiles: Flow<List<MacProfile>> = context.macChangerDataStore.data.map { prefs ->
        val raw = prefs[profilesKey].orEmpty()
        ProfileStoreSerializer.decode(raw).getOrDefault(emptyList())
    }

    suspend fun saveProfile(
        id: String?,
        name: String,
        interfaceName: String,
        macAddress: String
    ): Result<MacProfile> {
        val trimmedName = name.trim()
        val trimmedIface = interfaceName.trim()
        ProfileValidator.validate(trimmedName, trimmedIface, macAddress)
            .onFailure { return Result.failure(it) }

        val normalizedMac = (MacAddress.validate(macAddress) as MacValidationResult.Valid).normalized
        val saved = MacProfile(
            id = id ?: UUID.randomUUID().toString(),
            name = trimmedName,
            interfaceName = trimmedIface,
            macAddress = normalizedMac
        )

        context.macChangerDataStore.edit { prefs ->
            val current = ProfileStoreSerializer.decode(prefs[profilesKey].orEmpty())
                .getOrDefault(emptyList())
                .toMutableList()
            val idx = current.indexOfFirst { it.id == saved.id }
            if (idx >= 0) {
                current[idx] = saved
            } else {
                current.add(saved)
            }
            prefs[profilesKey] = ProfileStoreSerializer.encode(current)
        }
        return Result.success(saved)
    }

    /**
     * Persists imported profiles in a single DataStore transaction, so the
     * whole batch lands durably (survives process death) or not at all.
     * Profiles whose MAC is already saved are skipped.
     * Returns the number of profiles actually added.
     */
    suspend fun importProfiles(candidates: List<MacProfile>): Int {
        if (candidates.isEmpty()) return 0
        var added = 0
        context.macChangerDataStore.edit { prefs ->
            added = 0
            val current = ProfileStoreSerializer.decode(prefs[profilesKey].orEmpty())
                .getOrDefault(emptyList())
                .toMutableList()
            val existingMacs = current.mapTo(mutableSetOf()) { it.macAddress.uppercase() }
            for (candidate in candidates) {
                val valid = MacAddress.validate(candidate.macAddress)
                    as? MacValidationResult.Valid ?: continue
                if (!existingMacs.add(valid.normalized)) continue
                current += candidate.copy(macAddress = valid.normalized)
                added++
            }
            if (added > 0) {
                prefs[profilesKey] = ProfileStoreSerializer.encode(current)
            }
        }
        return added
    }

    suspend fun deleteProfile(profileId: String) {
        context.macChangerDataStore.edit { prefs ->
            val updated = ProfileStoreSerializer.decode(prefs[profilesKey].orEmpty())
                .getOrDefault(emptyList())
                .filterNot { it.id == profileId }
            prefs[profilesKey] = ProfileStoreSerializer.encode(updated)
        }
    }
}

class SettingsRepository(private val context: Context) {
    private val wifiOnlyKey = booleanPreferencesKey("wifi_only_interfaces")
    private val restoreOnBootKey = booleanPreferencesKey("restore_on_boot")
    private val lastIfaceKey = stringPreferencesKey("last_applied_iface")
    private val lastMacKey = stringPreferencesKey("last_applied_mac")

    val wifiOnly: Flow<Boolean> = context.macChangerDataStore.data.map { prefs ->
        prefs[wifiOnlyKey] ?: true
    }

    val restoreOnBoot: Flow<Boolean> = context.macChangerDataStore.data.map { prefs ->
        prefs[restoreOnBootKey] ?: false
    }

    val lastApplied: Flow<Pair<String, String>?> = context.macChangerDataStore.data.map { prefs ->
        val iface = prefs[lastIfaceKey]
        val mac = prefs[lastMacKey]
        if (!iface.isNullOrBlank() && !mac.isNullOrBlank()) iface to mac else null
    }

    suspend fun setWifiOnly(enabled: Boolean) {
        context.macChangerDataStore.edit { it[wifiOnlyKey] = enabled }
    }

    suspend fun setRestoreOnBoot(enabled: Boolean) {
        context.macChangerDataStore.edit { it[restoreOnBootKey] = enabled }
    }

    suspend fun saveLastApplied(iface: String, mac: String) {
        context.macChangerDataStore.edit {
            it[lastIfaceKey] = iface
            it[lastMacKey] = mac
        }
    }
}
