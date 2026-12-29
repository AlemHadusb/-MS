package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.security.SecurityUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "raay_equb_prefs")

data class SecuritySettingsState(
    val deviceId: String = "",
    val deviceSignature: String = "",
    val isDeviceBindingValid: Boolean = true,
    val adminPinHash: String = SecurityUtils.defaultAdminPinHash(),
    val autoTimeCheckEnabled: Boolean = true,
    val webAppUrl: String = AppPreferences.DEFAULT_WEB_APP_URL,
    val lastSyncTimestamp: Long = 0L,
    val hasSeededDefault: Boolean = false,
    val hasUnlockedWithPinOnce: Boolean = false,
    val biometricEnabled: Boolean = false,
    val pendingDeletedMemberIds: Set<String> = emptySet(),
    val pendingAdminEditedMemberIds: Set<String> = emptySet()
)

class AppPreferences(private val context: Context) {
    companion object {
        const val DEFAULT_WEB_APP_URL =
            "https://script.google.com/macros/s/AKfycbzBUkQJ8PxB94ETErAdskb-XodRA9taqdhNLP0cOobDMNfB-8D4UMikSM-QF5K7-dC6ag/exec"
    }

    private object Keys {
        val DEVICE_ID = stringPreferencesKey("device_id")
        val DEVICE_SIGNATURE = stringPreferencesKey("device_signature")
        val ADMIN_PIN_HASH = stringPreferencesKey("admin_pin_hash")
        val AUTO_TIME_CHECK_ENABLED = booleanPreferencesKey("auto_time_check_enabled")
        val WEB_APP_URL = stringPreferencesKey("web_app_url")
        val LAST_SYNC_TIMESTAMP = longPreferencesKey("last_sync_timestamp")
        val HAS_SEEDED_DEFAULT = booleanPreferencesKey("has_seeded_default")
        val HAS_UNLOCKED_WITH_PIN_ONCE = booleanPreferencesKey("has_unlocked_with_pin_once")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val PENDING_DELETED_MEMBER_IDS = stringPreferencesKey("pending_deleted_member_ids")
        val PENDING_ADMIN_EDITED_MEMBER_IDS = stringPreferencesKey("pending_admin_edited_member_ids")
    }

    val settingsFlow: Flow<SecuritySettingsState> = context.dataStore.data.map { prefs ->
        val deviceId = prefs[Keys.DEVICE_ID] ?: ""
        val signature = prefs[Keys.DEVICE_SIGNATURE] ?: ""
        val bindingValid = if (deviceId.isEmpty() && signature.isEmpty()) {
            true
        } else {
            SecurityUtils.verifyDeviceBinding(deviceId, signature)
        }
        val deletedSet = (prefs[Keys.PENDING_DELETED_MEMBER_IDS] ?: "")
            .split(",")
            .map { it.trim().uppercase() }
            .filter { it.isNotBlank() }
            .toSet()

        val adminEditedSet = (prefs[Keys.PENDING_ADMIN_EDITED_MEMBER_IDS] ?: "")
            .split(",")
            .map { it.trim().uppercase() }
            .filter { it.isNotBlank() }
            .toSet()

        SecuritySettingsState(
            deviceId = deviceId,
            deviceSignature = signature,
            isDeviceBindingValid = bindingValid,
            adminPinHash = prefs[Keys.ADMIN_PIN_HASH] ?: SecurityUtils.defaultAdminPinHash(),
            autoTimeCheckEnabled = prefs[Keys.AUTO_TIME_CHECK_ENABLED] ?: true,
            webAppUrl = DEFAULT_WEB_APP_URL,
            lastSyncTimestamp = prefs[Keys.LAST_SYNC_TIMESTAMP] ?: 0L,
            hasSeededDefault = prefs[Keys.HAS_SEEDED_DEFAULT] ?: false,
            hasUnlockedWithPinOnce = prefs[Keys.HAS_UNLOCKED_WITH_PIN_ONCE] ?: false,
            biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
            pendingDeletedMemberIds = deletedSet,
            pendingAdminEditedMemberIds = adminEditedSet
        )
    }

    suspend fun ensureDeviceBindingInitialized(): Boolean {
        var valid = true
        context.dataStore.edit { prefs ->
            val existingId = prefs[Keys.DEVICE_ID]
            val existingSig = prefs[Keys.DEVICE_SIGNATURE]
            if (existingId.isNullOrBlank() || existingSig.isNullOrBlank()) {
                val newId = SecurityUtils.generateDeviceId()
                prefs[Keys.DEVICE_ID] = newId
                prefs[Keys.DEVICE_SIGNATURE] = SecurityUtils.computeDeviceSignature(newId)
                if (prefs[Keys.ADMIN_PIN_HASH].isNullOrBlank()) {
                    prefs[Keys.ADMIN_PIN_HASH] = SecurityUtils.defaultAdminPinHash()
                }
                valid = true
            } else {
                valid = SecurityUtils.verifyDeviceBinding(existingId, existingSig)
            }
        }
        return valid
    }

    suspend fun rebindCurrentDevice() {
        context.dataStore.edit { prefs ->
            val newId = SecurityUtils.generateDeviceId()
            prefs[Keys.DEVICE_ID] = newId
            prefs[Keys.DEVICE_SIGNATURE] = SecurityUtils.computeDeviceSignature(newId)
        }
    }

    suspend fun getSnapshot(): SecuritySettingsState = settingsFlow.first()

    suspend fun markSeededDefault() {
        context.dataStore.edit { prefs ->
            prefs[Keys.HAS_SEEDED_DEFAULT] = true
        }
    }

    suspend fun verifyAdminPin(pin: String): Boolean {
        val currentHash = getSnapshot().adminPinHash
        return SecurityUtils.hashPin(pin) == currentHash
    }

    suspend fun updateAdminPin(newPin: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ADMIN_PIN_HASH] = SecurityUtils.hashPin(newPin)
        }
    }

    suspend fun setAutoTimeCheckEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AUTO_TIME_CHECK_ENABLED] = enabled
        }
    }

    suspend fun saveWebAppUrl(url: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.WEB_APP_URL] = url.trim()
        }
    }

    suspend fun updateLastSyncTimestamp(timestamp: Long) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_SYNC_TIMESTAMP] = timestamp
        }
    }

    suspend fun markUnlockedWithPinOnce() {
        context.dataStore.edit { prefs ->
            prefs[Keys.HAS_UNLOCKED_WITH_PIN_ONCE] = true
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.BIOMETRIC_ENABLED] = enabled
        }
    }

    suspend fun addPendingDeletedMemberId(memberId: String) {
        val clean = memberId.trim().uppercase()
        if (clean.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = (prefs[Keys.PENDING_DELETED_MEMBER_IDS] ?: "")
                .split(",")
                .map { it.trim().uppercase() }
                .filter { it.isNotBlank() }
                .toMutableSet()
            current.add(clean)
            prefs[Keys.PENDING_DELETED_MEMBER_IDS] = current.joinToString(",")
        }
    }

    suspend fun removePendingDeletedMemberId(memberId: String) {
        val clean = memberId.trim().uppercase()
        if (clean.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = (prefs[Keys.PENDING_DELETED_MEMBER_IDS] ?: "")
                .split(",")
                .map { it.trim().uppercase() }
                .filter { it.isNotBlank() }
                .toMutableSet()
            if (current.remove(clean)) {
                prefs[Keys.PENDING_DELETED_MEMBER_IDS] = current.joinToString(",")
            }
        }
    }

    suspend fun clearPendingDeletedMemberIds() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.PENDING_DELETED_MEMBER_IDS)
        }
    }

    suspend fun removePendingDeletedMemberIds(memberIds: Set<String>) {
        if (memberIds.isEmpty()) return
        val normalized = memberIds.map { it.trim().uppercase() }.toSet()
        context.dataStore.edit { prefs ->
            val current = (prefs[Keys.PENDING_DELETED_MEMBER_IDS] ?: "")
                .split(",")
                .map { it.trim().uppercase() }
                .filter { it.isNotBlank() }
                .toMutableSet()
            if (current.removeAll(normalized)) {
                prefs[Keys.PENDING_DELETED_MEMBER_IDS] = current.joinToString(",")
            }
        }
    }

    suspend fun addPendingAdminEditedMemberId(memberId: String) {
        val clean = memberId.trim().uppercase()
        if (clean.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = (prefs[Keys.PENDING_ADMIN_EDITED_MEMBER_IDS] ?: "")
                .split(",")
                .map { it.trim().uppercase() }
                .filter { it.isNotBlank() }
                .toMutableSet()
            current.add(clean)
            prefs[Keys.PENDING_ADMIN_EDITED_MEMBER_IDS] = current.joinToString(",")
        }
    }

    suspend fun setPendingAdminEditedMemberIds(memberIds: Set<String>) {
        val normalized = memberIds.map { it.trim().uppercase() }.filter { it.isNotBlank() }.toSet()
        context.dataStore.edit { prefs ->
            if (normalized.isEmpty()) {
                prefs.remove(Keys.PENDING_ADMIN_EDITED_MEMBER_IDS)
            } else {
                prefs[Keys.PENDING_ADMIN_EDITED_MEMBER_IDS] = normalized.joinToString(",")
            }
        }
    }

    suspend fun removePendingAdminEditedMemberIds(memberIds: Set<String>) {
        if (memberIds.isEmpty()) return
        val normalized = memberIds.map { it.trim().uppercase() }.toSet()
        context.dataStore.edit { prefs ->
            val current = (prefs[Keys.PENDING_ADMIN_EDITED_MEMBER_IDS] ?: "")
                .split(",")
                .map { it.trim().uppercase() }
                .filter { it.isNotBlank() }
                .toMutableSet()
            if (current.removeAll(normalized)) {
                prefs[Keys.PENDING_ADMIN_EDITED_MEMBER_IDS] = current.joinToString(",")
            }
        }
    }
}
