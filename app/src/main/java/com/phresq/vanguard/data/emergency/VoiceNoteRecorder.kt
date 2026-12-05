package com.phresq.vanguard.data.emergency

import android.content.Context
import android.media.MediaRecorder
import com.phresq.vanguard.data.security.SecureVaultManager
import java.io.File

/** 10-second encrypted offline voice SOS log. */
class VoiceNoteRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var output: File? = null

    fun start(): Boolean = try {
        output = File(context.filesDir, "voice_${System.currentTimeMillis()}.3gp")
        recorder = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) MediaRecorder(context)
                   else @Suppress("DEPRECATION") MediaRecorder()
        recorder?.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.THREE_GPP)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setOutputFile(output!!.absolutePath)
            prepare(); start()
        }
        true
    } catch (_: Exception) { false }

    fun stop(): Pair<Boolean, String> {
        return try {
            recorder?.stop(); recorder?.release(); recorder = null
            val f = output ?: return false to "No recording"
            val bytes = f.readBytes()
            val enc = SecureVaultManager(context).encryptData(android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP))
            File(context.filesDir, "vault_${f.name}.enc").writeBytes(enc.first + IvSep + enc.second)
            f.delete()
            true to "Encrypted voice note saved (${bytes.size} bytes)"
        } catch (_: Exception) { false to "Recorder unavailable" }
    }

    companion object { val IvSep = "::IV::".toByteArray() }
}
