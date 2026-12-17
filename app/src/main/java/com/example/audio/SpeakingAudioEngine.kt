package com.example.audio

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.ByteArrayOutputStream
import kotlin.math.sqrt

class SpeakingAudioEngine(private val scope: CoroutineScope) {

    companion object {
        private const val SAMPLE_RATE = 16000
        private const val MAX_MEMORY_BYTES = SAMPLE_RATE * 2 * 90 // ~90s max in RAM
    }

    private val _rmsLevel = MutableStateFlow(0f)
    val rmsLevel: StateFlow<Float> = _rmsLevel.asStateFlow()

    private val _isCapturing = MutableStateFlow(false)
    val isCapturing: StateFlow<Boolean> = _isCapturing.asStateFlow()

    private val _micAvailable = MutableStateFlow(false)
    val micAvailable: StateFlow<Boolean> = _micAvailable.asStateFlow()

    private val _hasRecording = MutableStateFlow(false)
    val hasRecording: StateFlow<Boolean> = _hasRecording.asStateFlow()

    private val _isPlayingBack = MutableStateFlow(false)
    val isPlayingBack: StateFlow<Boolean> = _isPlayingBack.asStateFlow()

    private var captureJob: Job? = null
    private var playbackJob: Job? = null
    private var recordedPcmBytes: ByteArray = ByteArray(0)

    @SuppressLint("MissingPermission")
    fun startCapture(hasRecordPermission: Boolean) {
        stopCapture()
        stopPlayback()
        recordedPcmBytes = ByteArray(0)
        _hasRecording.value = false

        if (!hasRecordPermission) {
            _micAvailable.value = false
            _isCapturing.value = false
            _rmsLevel.value = 0f
            return
        }

        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuf <= 0) {
            _micAvailable.value = false
            return
        }

        val bufferSize = maxOf(minBuf * 2, 2048)
        val record = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSize
            )
        } catch (_: Throwable) {
            null
        }

        if (record == null || record.state != AudioRecord.STATE_INITIALIZED) {
            try { record?.release() } catch (_: Throwable) {}
            _micAvailable.value = false
            return
        }

        _micAvailable.value = true
        _isCapturing.value = true

        captureJob = scope.launch(Dispatchers.IO) {
            val pcmBuffer = ShortArray(1024)
            val memoryStream = ByteArrayOutputStream()
            try {
                record.startRecording()
                while (isActive) {
                    val read = record.read(pcmBuffer, 0, pcmBuffer.size)
                    if (read > 0) {
                        var sumSquares = 0.0
                        for (i in 0 until read) {
                            val normalized = pcmBuffer[i] / 32768.0
                            sumSquares += normalized * normalized
                            if (memoryStream.size() < MAX_MEMORY_BYTES) {
                                val s = pcmBuffer[i].toInt()
                                memoryStream.write(s and 0xFF)
                                memoryStream.write((s shr 8) and 0xFF)
                            }
                        }
                        val rms = sqrt(sumSquares / read).toFloat().coerceIn(0f, 1f)
                        _rmsLevel.value = rms
                    }
                }
            } catch (_: Throwable) {
                _micAvailable.value = false
            } finally {
                try {
                    record.stop()
                } catch (_: Throwable) {}
                try {
                    record.release()
                } catch (_: Throwable) {}
                recordedPcmBytes = memoryStream.toByteArray()
                _hasRecording.value = recordedPcmBytes.size > 1600
                _isCapturing.value = false
                _rmsLevel.value = 0f
            }
        }
    }

    fun stopCapture() {
        captureJob?.cancel()
        captureJob = null
        _isCapturing.value = false
        _rmsLevel.value = 0f
    }

    fun togglePlayback() {
        if (_isPlayingBack.value) {
            stopPlayback()
        } else {
            playLastTake()
        }
    }

    fun playLastTake() {
        val bytes = recordedPcmBytes
        if (bytes.size <= 1600) return
        stopPlayback()
        _isPlayingBack.value = true

        playbackJob = scope.launch(Dispatchers.IO) {
            val minBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2048)

            var track: AudioTrack? = null
            try {
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                track.play()
                var offset = 0
                while (isActive && offset < bytes.size) {
                    val chunk = minOf(minBuf, bytes.size - offset)
                    val written = track.write(bytes, offset, chunk)
                    if (written <= 0) break
                    offset += written
                }
            } catch (_: Throwable) {
                // Ignore playback failures gracefully
            } finally {
                try { track?.stop() } catch (_: Throwable) {}
                try { track?.release() } catch (_: Throwable) {}
                _isPlayingBack.value = false
            }
        }
    }

    fun stopPlayback() {
        playbackJob?.cancel()
        playbackJob = null
        _isPlayingBack.value = false
    }

    fun clearRecording() {
        stopPlayback()
        recordedPcmBytes = ByteArray(0)
        _hasRecording.value = false
    }

    fun release() {
        stopCapture()
        stopPlayback()
        recordedPcmBytes = ByteArray(0)
    }
}
