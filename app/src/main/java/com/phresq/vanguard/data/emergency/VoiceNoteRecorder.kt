package com.phresq.vanguard.data.emergency

import android.content.Context
import android.media.MediaRecorder
import com.phresq.vanguard.data.security.SecureVaultManager
import java.io.File

/** 10-second encrypted offline voice SOS log. */
class VoiceNoteRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var output: File? = null

    fun start(): Boolean {
        recorder?.let { try { it.stop() } catch (_: Exception) {}; try { it.release() } catch (_: Exception) {}; recorder = null }
        return try {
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
    }

    fun stop(): Pair<Boolean, String> {
        var ok = false
        return try {
            recorder?.stop(); ok = true
            val r = recorder; recorder = null
            try { r?.release() } catch (_: Exception) {}
            val f = output ?: return false to "No recording"
            val bytes = f.readBytes()
            val enc = SecureVaultManager(context).encryptData(android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP))
            File(context.filesDir, "vault_${f.name}.enc").writeBytes(enc.first + IvSep + enc.second)
            f.delete()
            ok to "Encrypted voice note saved (${bytes.size} bytes)"
        } catch (_: Exception) {
            try { recorder?.release() } catch (_: Exception) {}; recorder = null
            output?.delete()
            false to "Recorder unavailable"
        }
    }

    companion object { val IvSep = "::IV::".toByteArray() }
}
