package com.example.voicerecorder

import android.content.Context
import androidx.security.crypto.EncryptedFile
import androidx.security.crypto.MasterKey
import java.io.File

/**
 * Encrypts recordings at rest using a hardware-backed master key in the
 * Android Keystore (AES-256-GCM via Jetpack Security / Tink). Plaintext audio
 * is written only to a temporary cache file during capture or playback, then
 * removed. Encrypted recordings live in filesDir/recordings and are never
 * readable without the Keystore key, which is bound to this app + device.
 */
class CryptoManager(private val context: Context) {

    private val masterKey: MasterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    val recordingsDir: File by lazy {
        File(context.filesDir, "recordings").apply { mkdirs() }
    }

    private fun encryptedFile(target: File): EncryptedFile =
        EncryptedFile.Builder(
            context,
            target,
            masterKey,
            EncryptedFile.FileEncryptionScheme.AES256_GCM_HKDF_4KB
        ).build()

    /** Encrypt [plainSource] into a new ".enc" file in the recordings dir. */
    fun encryptInto(plainSource: File, outputName: String): File {
        val outFile = File(recordingsDir, outputName)
        if (outFile.exists()) outFile.delete() // EncryptedFile refuses to overwrite
        val enc = encryptedFile(outFile)
        enc.openFileOutput().use { out ->
            plainSource.inputStream().use { input -> input.copyTo(out) }
        }
        return outFile
    }

    /** Decrypt an encrypted recording into a temp cache file for playback. */
    fun decryptToCache(encFile: File): File {
        val temp = File.createTempFile("play_", ".m4a", context.cacheDir)
        val enc = encryptedFile(encFile)
        enc.openFileInput().use { input ->
            temp.outputStream().use { out -> input.copyTo(out) }
        }
        return temp
    }

    fun listRecordings(): List<File> =
        recordingsDir.listFiles { f -> f.isFile && f.name.endsWith(".enc") }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
}
