package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ChronoMoodMode
import com.example.model.VaultAutoLockDelay
import com.example.ui.theme.AppearancePrefs
import com.example.ui.theme.KronoFontColorPreset
import com.example.ui.theme.KronoFontStylePreset
import com.example.ui.theme.KronoLetterSpacing
import com.example.util.KronoCrypto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "krono_prefs")

data class NotificationPrefs(
  val lowStorageEnabled: Boolean = true,
  val duplicatesEnabled: Boolean = true,
  val inactivityEnabled: Boolean = true,
  val activityEnabled: Boolean = true,
  val headsUpPushEnabled: Boolean = true,
  val backgroundMonitorEnabled: Boolean = true,
)

class KronoPreferences(private val context: Context) {
  companion object {
    private val KEY_USER_NAME = stringPreferencesKey("user_name")
    private val KEY_VAULT_PIN_HASH = stringPreferencesKey("vault_pin_hash")
    private val KEY_VAULT_PIN_SALT = stringPreferencesKey("vault_pin_salt")
    private val KEY_BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
    private val KEY_EXIT_ON_AUTH_FAIL = booleanPreferencesKey("exit_on_auth_fail")
    private val KEY_SEEDED_VERSION = stringPreferencesKey("seeded_version")
    private val KEY_DRIVE_CONNECTED = booleanPreferencesKey("drive_connected")
    private val KEY_DRIVE_EMAIL = stringPreferencesKey("drive_email")
    private val KEY_DRIVE_LAST_SYNC_MS = longPreferencesKey("drive_last_sync_ms")

    private val KEY_NOTIF_LOW_STORAGE = booleanPreferencesKey("notif_low_storage")
    private val KEY_NOTIF_DUPLICATES = booleanPreferencesKey("notif_duplicates")
    private val KEY_NOTIF_INACTIVITY = booleanPreferencesKey("notif_inactivity")
    private val KEY_NOTIF_ACTIVITY = booleanPreferencesKey("notif_activity")
    private val KEY_NOTIF_HEADS_UP_PUSH = booleanPreferencesKey("notif_heads_up_push")
    private val KEY_NOTIF_BG_MONITOR = booleanPreferencesKey("notif_bg_monitor")
    private val KEY_LAST_BG_LOW_STORAGE_MS = longPreferencesKey("last_bg_low_storage_ms")

    private val KEY_APPEARANCE_CUSTOM_ENABLED = booleanPreferencesKey("appearance_custom_enabled")
    private val KEY_APPEARANCE_FONT_COLOR = stringPreferencesKey("appearance_font_color")
    private val KEY_APPEARANCE_FONT_STYLE = stringPreferencesKey("appearance_font_style")
    private val KEY_APPEARANCE_BOLD_BOOST = booleanPreferencesKey("appearance_bold_boost")
    private val KEY_APPEARANCE_LETTER_SPACING = stringPreferencesKey("appearance_letter_spacing")
    private val KEY_APPEARANCE_OPTICAL_CRISPNESS = booleanPreferencesKey("appearance_optical_crispness")
    private val KEY_ACTION_SOUNDS_ENABLED = booleanPreferencesKey("action_sounds_enabled")
    private val KEY_APPEARANCE_CHRONO_MOOD = stringPreferencesKey("appearance_chrono_mood")
    private val KEY_VAULT_AUTO_LOCK_DELAY = stringPreferencesKey("vault_auto_lock_delay")
  }

  val userName: Flow<String> =
    context.dataStore.data.map { prefs -> prefs[KEY_USER_NAME] ?: "" }

  val vaultPinHash: Flow<String?> =
    context.dataStore.data.map { prefs -> prefs[KEY_VAULT_PIN_HASH] }

  val vaultPinSalt: Flow<String?> =
    context.dataStore.data.map { prefs -> prefs[KEY_VAULT_PIN_SALT] }

  val hasPinConfigured: Flow<Boolean> =
    context.dataStore.data.map { prefs -> !prefs[KEY_VAULT_PIN_HASH].isNullOrBlank() }

  val biometricEnabled: Flow<Boolean> =
    context.dataStore.data.map { prefs -> prefs[KEY_BIOMETRIC_ENABLED] ?: true }

  val exitOnAuthFail: Flow<Boolean> =
    context.dataStore.data.map { prefs -> prefs[KEY_EXIT_ON_AUTH_FAIL] ?: true }

  val vaultAutoLockDelay: Flow<VaultAutoLockDelay> =
    context.dataStore.data.map { prefs -> VaultAutoLockDelay.fromKey(prefs[KEY_VAULT_AUTO_LOCK_DELAY]) }

  val seededVersion: Flow<String?> =
    context.dataStore.data.map { prefs -> prefs[KEY_SEEDED_VERSION] }

  val driveConnected: Flow<Boolean> =
    context.dataStore.data.map { prefs -> prefs[KEY_DRIVE_CONNECTED] ?: false }

  val driveAccountEmail: Flow<String?> =
    context.dataStore.data.map { prefs -> prefs[KEY_DRIVE_EMAIL] }

  val lastDriveSyncMs: Flow<Long> =
    context.dataStore.data.map { prefs -> prefs[KEY_DRIVE_LAST_SYNC_MS] ?: 0L }

  val notificationPrefs: Flow<NotificationPrefs> =
    context.dataStore.data.map { prefs ->
      NotificationPrefs(
        lowStorageEnabled = prefs[KEY_NOTIF_LOW_STORAGE] ?: true,
        duplicatesEnabled = prefs[KEY_NOTIF_DUPLICATES] ?: true,
        inactivityEnabled = prefs[KEY_NOTIF_INACTIVITY] ?: true,
        activityEnabled = prefs[KEY_NOTIF_ACTIVITY] ?: true,
        headsUpPushEnabled = prefs[KEY_NOTIF_HEADS_UP_PUSH] ?: true,
        backgroundMonitorEnabled = prefs[KEY_NOTIF_BG_MONITOR] ?: true,
      )
    }

  val lastBgLowStorageAlertMs: Flow<Long> =
    context.dataStore.data.map { prefs -> prefs[KEY_LAST_BG_LOW_STORAGE_MS] ?: 0L }

  val appearancePrefs: Flow<AppearancePrefs> =
    context.dataStore.data.map { prefs ->
      AppearancePrefs(
        customStyleEnabled = prefs[KEY_APPEARANCE_CUSTOM_ENABLED] ?: true,
        fontColorPreset = KronoFontColorPreset.fromKey(prefs[KEY_APPEARANCE_FONT_COLOR]),
        fontStylePreset = KronoFontStylePreset.fromKey(prefs[KEY_APPEARANCE_FONT_STYLE]),
        boldWeightBoost = prefs[KEY_APPEARANCE_BOLD_BOOST] ?: true,
        letterSpacing = KronoLetterSpacing.fromKey(prefs[KEY_APPEARANCE_LETTER_SPACING]),
        opticalTextCrispness = prefs[KEY_APPEARANCE_OPTICAL_CRISPNESS] ?: true,
        actionSoundsEnabled = prefs[KEY_ACTION_SOUNDS_ENABLED] ?: true,
        chronoMoodMode = ChronoMoodMode.fromKey(prefs[KEY_APPEARANCE_CHRONO_MOOD]),
      )
    }

  suspend fun setUserName(name: String) {
    context.dataStore.edit { it[KEY_USER_NAME] = name.trim() }
  }

  suspend fun setVaultPin(pin: String) {
    context.dataStore.edit { prefs ->
      val salt = KronoCrypto.generateSalt()
      prefs[KEY_VAULT_PIN_SALT] = salt
      prefs[KEY_VAULT_PIN_HASH] = KronoCrypto.hashPin(pin, salt)
    }
  }

  suspend fun setBiometricEnabled(enabled: Boolean) {
    context.dataStore.edit { it[KEY_BIOMETRIC_ENABLED] = enabled }
  }

  suspend fun setExitOnAuthFail(enabled: Boolean) {
    context.dataStore.edit { it[KEY_EXIT_ON_AUTH_FAIL] = enabled }
  }

  suspend fun setVaultAutoLockDelay(delay: VaultAutoLockDelay) {
    context.dataStore.edit { it[KEY_VAULT_AUTO_LOCK_DELAY] = delay.key }
  }

  suspend fun setSeededVersion(version: String) {
    context.dataStore.edit { it[KEY_SEEDED_VERSION] = version }
  }

  suspend fun setDriveConnection(connected: Boolean, email: String?) {
    context.dataStore.edit { prefs ->
      prefs[KEY_DRIVE_CONNECTED] = connected
      if (email != null) {
        prefs[KEY_DRIVE_EMAIL] = email
      } else {
        prefs.remove(KEY_DRIVE_EMAIL)
      }
    }
  }

  suspend fun setLastDriveSyncMs(timestampMs: Long) {
    context.dataStore.edit { prefs ->
      prefs[KEY_DRIVE_LAST_SYNC_MS] = timestampMs
    }
  }

  suspend fun setNotifLowStorage(enabled: Boolean) {
    context.dataStore.edit { it[KEY_NOTIF_LOW_STORAGE] = enabled }
  }

  suspend fun setNotifDuplicates(enabled: Boolean) {
    context.dataStore.edit { it[KEY_NOTIF_DUPLICATES] = enabled }
  }

  suspend fun setNotifInactivity(enabled: Boolean) {
    context.dataStore.edit { it[KEY_NOTIF_INACTIVITY] = enabled }
  }

  suspend fun setNotifActivity(enabled: Boolean) {
    context.dataStore.edit { it[KEY_NOTIF_ACTIVITY] = enabled }
  }

  suspend fun setNotifHeadsUpPush(enabled: Boolean) {
    context.dataStore.edit { it[KEY_NOTIF_HEADS_UP_PUSH] = enabled }
  }

  suspend fun setNotifBackgroundMonitor(enabled: Boolean) {
    context.dataStore.edit { it[KEY_NOTIF_BG_MONITOR] = enabled }
  }

  suspend fun setLastBgLowStorageAlertMs(timestampMs: Long) {
    context.dataStore.edit { it[KEY_LAST_BG_LOW_STORAGE_MS] = timestampMs }
  }

  suspend fun setCustomStyleEnabled(enabled: Boolean) {
    context.dataStore.edit { it[KEY_APPEARANCE_CUSTOM_ENABLED] = enabled }
  }

  suspend fun setFontColorPreset(preset: KronoFontColorPreset) {
    context.dataStore.edit { it[KEY_APPEARANCE_FONT_COLOR] = preset.key }
  }

  suspend fun setFontStylePreset(preset: KronoFontStylePreset) {
    context.dataStore.edit { it[KEY_APPEARANCE_FONT_STYLE] = preset.key }
  }

  suspend fun setBoldWeightBoost(enabled: Boolean) {
    context.dataStore.edit { it[KEY_APPEARANCE_BOLD_BOOST] = enabled }
  }

  suspend fun setLetterSpacing(spacing: KronoLetterSpacing) {
    context.dataStore.edit { it[KEY_APPEARANCE_LETTER_SPACING] = spacing.key }
  }

  suspend fun setOpticalTextCrispness(enabled: Boolean) {
    context.dataStore.edit { it[KEY_APPEARANCE_OPTICAL_CRISPNESS] = enabled }
  }

  suspend fun setActionSoundsEnabled(enabled: Boolean) {
    context.dataStore.edit { it[KEY_ACTION_SOUNDS_ENABLED] = enabled }
  }

  suspend fun setChronoMoodMode(mode: ChronoMoodMode) {
    context.dataStore.edit { it[KEY_APPEARANCE_CHRONO_MOOD] = mode.key }
  }

  suspend fun resetAppearanceDefaults() {
    val d = AppearancePrefs()
    context.dataStore.edit { prefs ->
      prefs[KEY_APPEARANCE_CUSTOM_ENABLED] = d.customStyleEnabled
      prefs[KEY_APPEARANCE_FONT_COLOR] = d.fontColorPreset.key
      prefs[KEY_APPEARANCE_FONT_STYLE] = d.fontStylePreset.key
      prefs[KEY_APPEARANCE_BOLD_BOOST] = d.boldWeightBoost
      prefs[KEY_APPEARANCE_LETTER_SPACING] = d.letterSpacing.key
      prefs[KEY_APPEARANCE_OPTICAL_CRISPNESS] = d.opticalTextCrispness
      prefs[KEY_ACTION_SOUNDS_ENABLED] = d.actionSoundsEnabled
      prefs[KEY_APPEARANCE_CHRONO_MOOD] = d.chronoMoodMode.key
    }
  }
}
