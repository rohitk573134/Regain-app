package com.example.domain

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

enum class AmbientSoundscape(val label: String, val subtitle: String) {
    OFF("Silent", "No background audio"),
    BROWN_NOISE("Brown Noise", "Warm deep rumble for concentration"),
    RAIN("Gentle Rain", "Soft filtered rainfall texture"),
    FOREST("Forest Breeze", "Swaying wind & distant leaves")
}

object AmbientAudioEngine {

    private const val SAMPLE_RATE = 22050
    private val _currentSound = MutableStateFlow(AmbientSoundscape.OFF)
    val currentSound: StateFlow<AmbientSoundscape> = _currentSound.asStateFlow()

    private val _volume = MutableStateFlow(0.45f)
    val volume: StateFlow<Float> = _volume.asStateFlow()

    @Volatile
    private var isPlaying = false
    private var audioThread: Thread? = null

    fun setVolume(value: Float) {
        _volume.value = value.coerceIn(0f, 1f)
    }

    @Synchronized
    fun start(soundscape: AmbientSoundscape, volumeLevel: Float = _volume.value) {
        _volume.value = volumeLevel.coerceIn(0f, 1f)
        if (soundscape == AmbientSoundscape.OFF) {
            stop()
            return
        }
        if (_currentSound.value == soundscape && isPlaying) return

        stopInternal()
        _currentSound.value = soundscape
        isPlaying = true

        audioThread = thread(start = true, isDaemon = true, name = "FocusFlowAmbientAudio") {
            runSynthesisLoop(soundscape)
        }
    }

    @Synchronized
    fun stop() {
        stopInternal()
        _currentSound.value = AmbientSoundscape.OFF
    }

    private fun stopInternal() {
        isPlaying = false
        runCatching { audioThread?.join(300L) }
        audioThread = null
    }

    private fun runSynthesisLoop(soundscape: AmbientSoundscape) {
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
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
        }.getOrNull() ?: return

        val dspState = DspState()
        val buffer = ShortArray(minBuf / 2)

        runCatching {
            track.play()
            while (isPlaying) {
                fillBuffer(soundscape, buffer, _volume.value, dspState)
                track.write(buffer, 0, buffer.size)
            }
            track.stop()
        }
        runCatching { track.release() }
    }

    internal class DspState(
        var brownAcc: Double = 0.0,
        var lowPass1: Double = 0.0,
        var lowPass2: Double = 0.0,
        var lfoPhase: Double = 0.0,
        val random: Random = Random(42)
    )

    internal fun fillBuffer(
        soundscape: AmbientSoundscape,
        buffer: ShortArray,
        volumeLevel: Float,
        state: DspState
    ) {
        val gain = volumeLevel.coerceIn(0f, 1f) * 0.65
        for (i in buffer.indices) {
            val white = state.random.nextDouble(-1.0, 1.0)
            val sample = when (soundscape) {
                AmbientSoundscape.OFF -> 0.0
                AmbientSoundscape.BROWN_NOISE -> {
                    state.brownAcc = (state.brownAcc + 0.028 * white) / 1.018
                    (state.brownAcc * 3.2).coerceIn(-1.0, 1.0)
                }
                AmbientSoundscape.RAIN -> {
                    // Pink-ish rain texture with soft droplet modulation
                    state.lowPass1 = state.lowPass1 * 0.78 + white * 0.22
                    state.lowPass2 = state.lowPass2 * 0.92 + state.lowPass1 * 0.08
                    val droplet = if (state.random.nextInt(900) == 0) white * 0.45 else 0.0
                    ((state.lowPass1 * 0.65 + state.lowPass2 * 0.55 + droplet) * 1.4).coerceIn(-1.0, 1.0)
                }
                AmbientSoundscape.FOREST -> {
                    // Slow swaying wind LFO modulating filtered breeze
                    state.lfoPhase += (2.0 * PI * 0.14) / SAMPLE_RATE
                    if (state.lfoPhase > 2.0 * PI) state.lfoPhase -= 2.0 * PI
                    val breezeEnvelope = 0.45 + 0.45 * sin(state.lfoPhase)
                    state.lowPass1 = state.lowPass1 * 0.94 + white * 0.06
                    state.lowPass2 = state.lowPass2 * 0.985 + state.lowPass1 * 0.015
                    (state.lowPass2 * 4.5 * breezeEnvelope).coerceIn(-1.0, 1.0)
                }
            }
            buffer[i] = (sample * gain * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }
}
