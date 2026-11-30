package com.focuslock.fl.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.concurrent.thread
import kotlin.random.Random

enum class AmbientSoundMode(val displayName: String) {
    OFF("Tắt âm nền"),
    BROWN_NOISE("Brown Noise (Trầm ấm)"),
    WHITE_NOISE("White Noise (Dịu nhẹ)"),
    SOFT_RAIN("Tiếng mưa rơi êm")
}

class ProceduralNoiseEngine {

    private val _mode = MutableStateFlow(AmbientSoundMode.OFF)
    val mode: StateFlow<AmbientSoundMode> = _mode.asStateFlow()

    private val _volume = MutableStateFlow(0.45f)
    val volume: StateFlow<Float> = _volume.asStateFlow()

    @Volatile
    private var running = false
    private var workerThread: Thread? = null
    private var audioTrack: AudioTrack? = null

    @Synchronized
    fun setMode(newMode: AmbientSoundMode) {
        _mode.value = newMode
        if (newMode == AmbientSoundMode.OFF) {
            stopInternal()
        } else if (!running) {
            startInternal()
        }
    }

    fun cycleMode() {
        val values = AmbientSoundMode.entries
        val nextIndex = (values.indexOf(_mode.value) + 1) % values.size
        setMode(values[nextIndex])
    }

    fun setVolume(level: Float) {
        val clamped = level.coerceIn(0.05f, 1.0f)
        _volume.value = clamped
        audioTrack?.setVolume(clamped)
    }

    @Synchronized
    fun stop() {
        _mode.value = AmbientSoundMode.OFF
        stopInternal()
    }

    private fun startInternal() {
        running = true
        val sampleRate = 44100
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        track.setVolume(_volume.value)
        track.play()
        audioTrack = track

        workerThread = thread(start = true, isDaemon = true, name = "FL-ProceduralNoise") {
            val buffer = ShortArray(2048)
            var brownLast = 0.0
            var lpLast = 0.0
            var rainEnv = 0.0
            var b0 = 0.0
            var b1 = 0.0
            var b2 = 0.0

            try {
                while (running) {
                    val activeMode = _mode.value
                    if (activeMode == AmbientSoundMode.OFF) break

                    for (i in buffer.indices) {
                        val white = Random.nextDouble(-1.0, 1.0)
                        val sample = when (activeMode) {
                            AmbientSoundMode.BROWN_NOISE -> {
                                brownLast = (brownLast + (0.022 * white)) / 1.022
                                (brownLast * 3.4).coerceIn(-0.95, 0.95)
                            }
                            AmbientSoundMode.WHITE_NOISE -> {
                                // Lọc thông thấp nhẹ để tiếng White Noise êm tai, không chói gắt
                                lpLast = lpLast + 0.28 * (white - lpLast)
                                (lpLast * 0.35).coerceIn(-0.95, 0.95)
                            }
                            AmbientSoundMode.SOFT_RAIN -> {
                                // Pink-filtered base + hạt mưa ngẫu nhiên êm dịu
                                b0 = 0.99765 * b0 + white * 0.0990460
                                b1 = 0.96300 * b1 + white * 0.2965164
                                b2 = 0.57000 * b2 + white * 1.0526913
                                val pink = (b0 + b1 + b2 + white * 0.1848) * 0.09

                                if (Random.nextDouble() < 0.0018) {
                                    rainEnv = Random.nextDouble(0.18, 0.42)
                                }
                                rainEnv *= 0.994
                                val droplet = white * rainEnv * 0.35
                                (pink + droplet).coerceIn(-0.95, 0.95)
                            }
                            AmbientSoundMode.OFF -> 0.0
                        }
                        buffer[i] = (sample * Short.MAX_VALUE).toInt().toShort()
                    }
                    track.write(buffer, 0, buffer.size)
                }
            } catch (_: Exception) {
                // Dừng luồng an toàn khi AudioTrack giải phóng
            } finally {
                try {
                    track.stop()
                } catch (_: Exception) {}
                try {
                    track.release()
                } catch (_: Exception) {}
            }
        }
    }

    private fun stopInternal() {
        running = false
        audioTrack = null
        workerThread = null
    }
}
