package com.example.voicerecorder

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.voicerecorder.databinding.ActivityMainBinding
import java.io.File

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var crypto: CryptoManager
    private lateinit var prefs: Prefs
    private lateinit var adapter: RecordingsAdapter

    private var isRecording = false
    private var player: MediaPlayer? = null
    private var unlocked = false

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val micGranted = result[Manifest.permission.RECORD_AUDIO] == true
        if (!micGranted) {
            Toast.makeText(this, R.string.mic_required, Toast.LENGTH_LONG).show()
        }
        updateRecordButton()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        crypto = CryptoManager(this)
        prefs = Prefs(this)

        setupRecyclerView()
        setupEnableToggle()
        setupAutoRecordToggle()
        setupRecordButton()
        setupUnlockButton()

        requestNeededPermissions()
    }

    private fun setupRecyclerView() {
        adapter = RecordingsAdapter(
            emptyList(),
            onPlay = { playRecording(it) },
            onDelete = { confirmDelete(it) }
        )
        binding.recordingsList.layoutManager = LinearLayoutManager(this)
        binding.recordingsList.adapter = adapter
    }

    private fun setupEnableToggle() {
        binding.enableSwitch.isChecked = prefs.recordingEnabled
        binding.enableSwitch.setOnCheckedChangeListener { _, checked ->
            prefs.recordingEnabled = checked
            if (!checked && isRecording) stopRecording()
            updateRecordButton()
        }
    }

    private fun setupAutoRecordToggle() {
        binding.autoRecordSwitch.isChecked = prefs.autoRecordCalls
        binding.autoRecordSwitch.setOnCheckedChangeListener { _, checked ->
            prefs.autoRecordCalls = checked
            if (checked) requestPhonePermission()
        }
    }

    private fun setupRecordButton() {
        binding.recordButton.setOnClickListener {
            if (isRecording) stopRecording() else startRecording()
        }
        updateRecordButton()
    }

    private fun setupUnlockButton() {
        binding.unlockButton.setOnClickListener {
            AuthManager.authenticate(
                this,
                onSuccess = {
                    unlocked = true
                    binding.lockedHint.visibility = android.view.View.GONE
                    binding.unlockButton.visibility = android.view.View.GONE
                    refreshRecordings()
                },
                onError = { msg -> Toast.makeText(this, msg, Toast.LENGTH_LONG).show() }
            )
        }
    }

    private fun updateRecordButton() {
        val micGranted = ContextCompat.checkSelfPermission(
            this, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        val enabled = prefs.recordingEnabled && micGranted
        binding.recordButton.isEnabled = enabled
        binding.recordButton.text = getString(
            if (isRecording) R.string.stop_recording else R.string.start_recording
        )
        binding.statusText.text = getString(
            when {
                !prefs.recordingEnabled -> R.string.status_disabled
                isRecording -> R.string.status_recording
                else -> R.string.status_idle
            }
        )
    }

    private fun startRecording() {
        if (!prefs.recordingEnabled) return
        val intent = Intent(this, RecordingService::class.java).apply {
            action = RecordingService.ACTION_START
        }
        ContextCompat.startForegroundService(this, intent)
        isRecording = true
        updateRecordButton()
    }

    private fun stopRecording() {
        val intent = Intent(this, RecordingService::class.java).apply {
            action = RecordingService.ACTION_STOP
        }
        startService(intent)
        isRecording = false
        updateRecordButton()
        // Give the service a moment to encrypt, then refresh if unlocked.
        binding.root.postDelayed({ if (unlocked) refreshRecordings() }, 800)
    }

    private fun refreshRecordings() {
        val items = crypto.listRecordings()
        adapter.update(items)
        binding.emptyText.visibility =
            if (items.isEmpty()) android.view.View.VISIBLE else android.view.View.GONE
    }

    private fun playRecording(encFile: File) {
        stopPlayback()
        try {
            val temp = crypto.decryptToCache(encFile)
            player = MediaPlayer().apply {
                setDataSource(temp.absolutePath)
                setOnCompletionListener {
                    temp.delete()
                    stopPlayback()
                }
                prepare()
                start()
            }
            Toast.makeText(this, R.string.playing, Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, getString(R.string.play_error, e.message), Toast.LENGTH_LONG).show()
        }
    }

    private fun stopPlayback() {
        player?.apply {
            try { if (isPlaying) stop() } catch (_: Exception) {}
            release()
        }
        player = null
    }

    private fun confirmDelete(file: File) {
        AlertDialog.Builder(this)
            .setTitle(R.string.delete_title)
            .setMessage(R.string.delete_message)
            .setPositiveButton(R.string.delete) { _, _ ->
                file.delete()
                refreshRecordings()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun requestNeededPermissions() {
        val needed = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (prefs.autoRecordCalls) {
            needed.add(Manifest.permission.READ_PHONE_STATE)
        }
        val toRequest = needed.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (toRequest.isNotEmpty()) {
            permissionLauncher.launch(toRequest.toTypedArray())
        }
    }

    private fun requestPhonePermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE)
            != PackageManager.PERMISSION_GRANTED
        ) {
            permissionLauncher.launch(arrayOf(Manifest.permission.READ_PHONE_STATE))
        }
    }

    override fun onStop() {
        super.onStop()
        stopPlayback()
    }
}
