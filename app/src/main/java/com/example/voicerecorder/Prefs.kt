package com.example.voicerecorder

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/** Small encrypted preference store for the recording enable/disable toggle. */
class Prefs(context: Context) {

    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val prefs = EncryptedSharedPreferences.create(
        context,
        "settings",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    var recordingEnabled: Boolean
        get() = prefs.getBoolean(KEY_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_ENABLED, value).apply()

    /** Auto-start recording when a phone call becomes active. Off by default. */
    var autoRecordCalls: Boolean
        get() = prefs.getBoolean(KEY_AUTO_CALLS, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_CALLS, value).apply()

    companion object {
        private const val KEY_ENABLED = "recording_enabled"
        private const val KEY_AUTO_CALLS = "auto_record_calls"
    }
}
