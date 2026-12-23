package app.dapter.finance.presentation.chat

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Lightweight in-memory 16 kHz mono 16-bit PCM -> RIFF/WAV recorder for offline Gemma 4 Audio
 * transcription (`Content.AudioBytes`). Zero temp files written to disk; reports live normalized
 * RMS amplitude (`0f..1f`) for the Gemini Live composer energy glow.
 */
class OfflineWavAudioRecorder {

    @Volatile
    private var recordingJob: Job? = null

    @Volatile
    private var isStopping: Boolean = false

    @Volatile
    private var activeRecorder: AudioRecord? = null

    private val pcmBuffer = ByteArrayOutputStream()

    @SuppressLint("MissingPermission")
    fun start(
        scope: CoroutineScope,
        onAmplitude: (Float) -> Unit = {},
        onAutoStopped: (ByteArray) -> Unit = {},
        onError: (String) -> Unit = {},
    ): Boolean {
        if (recordingJob?.isActive == true) return false
        isStopping = false
        synchronized(pcmBuffer) { pcmBuffer.reset() }

        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBuf <= 0) {
            onError("AudioRecord unavailable on this device")
            return false
        }
        val bufSize = (minBuf * 2).coerceAtLeast(4096)

        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufSize,
            )
        } catch (t: Throwable) {
            onError(t.message ?: "Unable to initialize microphone")
            return false
        }

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            onError("Microphone initialization failed")
            return false
        }

        activeRecorder = recorder
        recorder.startRecording()

        recordingJob = scope.launch(Dispatchers.IO) {
            val chunk = ShortArray(1024)
            val byteChunk = ByteArray(chunk.size * 2)
            val maxBytes = SAMPLE_RATE_HZ * 2 * MAX_DURATION_SECONDS
            var totalBytes = 0
            try {
                while (isActive && !isStopping && totalBytes < maxBytes) {
                    val read = recorder.read(chunk, 0, chunk.size)
                    if (read > 0) {
                        var sumSq = 0.0
                        for (i in 0 until read) {
                            val s = chunk[i].toInt()
                            sumSq += s.toDouble() * s.toDouble()
                            byteChunk[i * 2] = (s and 0xFF).toByte()
                            byteChunk[i * 2 + 1] = ((s shr 8) and 0xFF).toByte()
                        }
                        val rms = sqrt(sumSq / read.coerceAtLeast(1)) / 32768.0
                        onAmplitude((rms.toFloat() * 6f).coerceIn(0f, 1f))
                        synchronized(pcmBuffer) {
                            pcmBuffer.write(byteChunk, 0, read * 2)
                        }
                        totalBytes += read * 2
                    }
                }
                val autoHitLimit = totalBytes >= maxBytes && !isStopping
                if (autoHitLimit) {
                    val wav = finishInternal()
                    onAutoStopped(wav)
                }
            } catch (t: Throwable) {
                if (!isStopping) {
                    onError(t.message ?: "Audio capture error")
                }
            }
        }
        return true
    }

    fun stopAndBuildWav(): ByteArray {
        isStopping = true
        recordingJob?.cancel()
        recordingJob = null
        return finishInternal()
    }

    fun release() {
        isStopping = true
        recordingJob?.cancel()
        recordingJob = null
        try {
            activeRecorder?.stop()
        } catch (_: Throwable) {
        }
        try {
            activeRecorder?.release()
        } catch (_: Throwable) {
        }
        activeRecorder = null
        synchronized(pcmBuffer) { pcmBuffer.reset() }
    }

    private fun finishInternal(): ByteArray {
        val rec = activeRecorder
        activeRecorder = null
        if (rec != null) {
            try {
                if (rec.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    rec.stop()
                }
            } catch (_: Throwable) {
            }
            try {
                rec.release()
            } catch (_: Throwable) {
            }
        }
        val pcm = synchronized(pcmBuffer) {
            val bytes = pcmBuffer.toByteArray()
            pcmBuffer.reset()
            bytes
        }
        return encodePcm16ToWav(pcm, SAMPLE_RATE_HZ, CHANNELS)
    }

    companion object {
        const val SAMPLE_RATE_HZ = 16_000
        const val CHANNELS = 1
        const val MAX_DURATION_SECONDS = 20

        fun encodePcm16ToWav(
            pcmBytes: ByteArray,
            sampleRate: Int = SAMPLE_RATE_HZ,
            channels: Int = CHANNELS,
        ): ByteArray {
            val bitsPerSample = 16
            val byteRate = sampleRate * channels * bitsPerSample / 8
            val blockAlign = channels * bitsPerSample / 8
            val totalDataLen = pcmBytes.size + 36
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
                put("RIFF".toByteArray(Charsets.US_ASCII))
                putInt(totalDataLen)
                put("WAVE".toByteArray(Charsets.US_ASCII))
                put("fmt ".toByteArray(Charsets.US_ASCII))
                putInt(16) // PCM chunk size
                putShort(1.toShort()) // AudioFormat = PCM
                putShort(channels.toShort())
                putInt(sampleRate)
                putInt(byteRate)
                putShort(blockAlign.toShort())
                putShort(bitsPerSample.toShort())
                put("data".toByteArray(Charsets.US_ASCII))
                putInt(pcmBytes.size)
            }.array()
            return ByteArray(header.size + pcmBytes.size).apply {
                System.arraycopy(header, 0, this, 0, header.size)
                System.arraycopy(pcmBytes, 0, this, header.size, pcmBytes.size)
            }
        }
    }
}
