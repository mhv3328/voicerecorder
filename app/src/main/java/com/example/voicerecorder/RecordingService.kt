package com.example.voicerecorder

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Foreground service that records microphone audio. It ALWAYS runs in the
 * foreground with a persistent, non-dismissible notification so recording is
 * never hidden from the person using the phone. On stop, the captured audio is
 * encrypted and the plaintext temp file is deleted.
 *
 * Note on call audio: Android 10+ blocks third-party apps from the call audio
 * stream. This service records from the MIC source, which captures a call only
 * when it is on speakerphone. It does not tap the telephony stream.
 */
class RecordingService : Service() {

    private var recorder: MediaRecorder? = null
    private var tempFile: File? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startRecording()
            ACTION_STOP -> stopRecording()
        }
        return START_NOT_STICKY
    }

    private fun startRecording() {
        if (recorder != null) return // already recording

        createChannel()
        val notification = buildNotification()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }

            val temp = File.createTempFile("rec_", ".m4a", cacheDir)
            tempFile = temp

            recorder = buildRecorder().apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(128_000)
                setAudioSamplingRate(44_100)
                setOutputFile(temp.absolutePath)
                prepare()
                start()
            }
        } catch (e: Exception) {
            // On Android 13/14 the OS can refuse a mic foreground service started
            // from the background (e.g. auto-triggered by a call). Clean up quietly.
            recorder?.runCatching { release() }
            recorder = null
            tempFile?.delete()
            tempFile = null
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun stopRecording() {
        try {
            recorder?.apply {
                stop()
                release()
            }
        } catch (_: Exception) {
            // stop() throws if called before any frames were captured; ignore.
        } finally {
            recorder = null
        }

        tempFile?.let { temp ->
            if (temp.exists() && temp.length() > 0) {
                val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                CryptoManager(this).encryptInto(temp, "rec_$stamp.enc")
            }
            temp.delete()
        }
        tempFile = null

        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun buildRecorder(): MediaRecorder =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(this)
        else @Suppress("DEPRECATION") MediaRecorder()

    private fun createChannel() {
        val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.recording_channel),
            NotificationManager.IMPORTANCE_LOW
        ).apply { description = getString(R.string.recording_channel_desc) }
        mgr.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.recording_active))
            .setContentText(getString(R.string.recording_active_text))
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .build()
    }

    companion object {
        const val ACTION_START = "com.example.voicerecorder.START"
        const val ACTION_STOP = "com.example.voicerecorder.STOP"
        private const val CHANNEL_ID = "recording_channel"
        private const val NOTIFICATION_ID = 42
    }
}
