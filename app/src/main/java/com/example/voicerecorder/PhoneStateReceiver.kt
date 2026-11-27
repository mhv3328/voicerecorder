package com.example.voicerecorder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat

/**
 * Starts recording when a call becomes active (OFFHOOK — an outgoing call or an
 * answered incoming call) and stops when it ends (IDLE). Only acts when both the
 * master "enable recording" switch and the "auto-record calls" switch are on.
 *
 * The recording itself still goes through RecordingService, so it always shows
 * the ongoing notification — nothing is captured silently.
 */
class PhoneStateReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return

        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        // The system can deliver the same state more than once; ignore repeats.
        if (state == lastState) return
        lastState = state

        val prefs = Prefs(context)
        if (!prefs.recordingEnabled || !prefs.autoRecordCalls) return

        when (state) {
            TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                val start = Intent(context, RecordingService::class.java).apply {
                    action = RecordingService.ACTION_START
                }
                ContextCompat.startForegroundService(context, start)
            }
            TelephonyManager.EXTRA_STATE_IDLE -> {
                val stop = Intent(context, RecordingService::class.java).apply {
                    action = RecordingService.ACTION_STOP
                }
                context.startService(stop)
            }
        }
    }

    companion object {
        private var lastState: String? = null
    }
}
