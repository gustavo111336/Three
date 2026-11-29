package com.example.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.ToneGenerator
import android.speech.tts.TextToSpeech
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class AudioAndVoiceManager(private val context: Context) {
    private var audioRecord: AudioRecord? = null
    private var voiceJob: Job? = null
    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private var toneGenerator: ToneGenerator? = null

    init {
        try {
            toneGenerator = ToneGenerator(AudioManager.STREAM_MUSIC, 85)
        } catch (_: Exception) {}

        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts?.language = Locale.Builder().setLanguage("pt").setRegion("BR").build()
                    isTtsReady = true
                }
            }
        } catch (_: Exception) {}
    }

    fun speak(text: String, enabled: Boolean) {
        // Google voice removed per user request; text subtitles are displayed in chat/hud.
    }

    fun stopSpeaking() {
        try {
            tts?.stop()
        } catch (_: Exception) {}
    }

    fun playJumpscareAlarm() {
        try {
            toneGenerator?.startTone(ToneGenerator.TONE_CDMA_EMERGENCY_RINGBACK, 1400)
        } catch (_: Exception) {}
    }

    fun playMotherFridgeJumpscare() {
        try {
            // Loud screech alarm tone burst
            toneGenerator?.startTone(ToneGenerator.TONE_CDMA_EMERGENCY_RINGBACK, 1600)
        } catch (_: Exception) {}

        // Synthesize a visceral, terrifying loud horror screech (high frequencies + distorted noise)
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val sampleRate = 22050
                val durationMs = 1400
                val numSamples = (sampleRate * durationMs / 1000)
                val buffer = ShortArray(numSamples)
                var phase1 = 0.0
                var phase2 = 0.0
                var phase3 = 0.0
                val rand = Random()

                for (i in 0 until numSamples) {
                    val t = i.toDouble() / sampleRate
                    // Harsh screech frequencies with pitch modulation
                    val freq1 = 3200.0 + 800.0 * sin(t * 52.0) - (t * 700.0)
                    val freq2 = 4100.0 + 600.0 * sin(t * 36.0)
                    val freq3 = 2100.0 + 450.0 * cos(t * 70.0)

                    phase1 += 2.0 * PI * freq1 / sampleRate
                    phase2 += 2.0 * PI * freq2 / sampleRate
                    phase3 += 2.0 * PI * freq3 / sampleRate

                    val wave1 = sin(phase1)
                    val wave2 = if (sin(phase2) > 0) 0.85 else -0.85
                    val wave3 = sin(phase3)
                    val distortionNoise = (rand.nextDouble() * 2.0 - 1.0) * 0.4

                    val envelope = when {
                        i < sampleRate * 0.04 -> i / (sampleRate * 0.04)
                        i > numSamples - (sampleRate * 0.35) -> (numSamples - i).toDouble() / (sampleRate * 0.35)
                        else -> 1.0
                    }

                    var s = (wave1 * 0.42 + wave2 * 0.32 + wave3 * 0.26 + distortionNoise) * envelope
                    if (s > 1.0) s = 1.0
                    if (s < -1.0) s = -1.0
                    buffer[i] = (s * 32767.0).toInt().toShort()
                }

                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(buffer.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(buffer, 0, buffer.size)
                track.setVolume(1.0f)
                track.play()
                delay(1500)
                track.stop()
                track.release()
            } catch (_: Exception) {}
        }
    }

    fun playHeartbeatThump() {
        try {
            toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP, 70)
        } catch (_: Exception) {}
    }

    fun playGlitchBeep() {
        try {
            toneGenerator?.startTone(ToneGenerator.TONE_PROP_NACK, 120)
        } catch (_: Exception) {}
    }

    fun playPhoneRing() {
        try {
            toneGenerator?.startTone(ToneGenerator.TONE_SUP_RINGTONE, 650)
        } catch (_: Exception) {}
    }

    fun playPhantomKnock() {
        try {
            toneGenerator?.startTone(ToneGenerator.TONE_DTMF_0, 95)
        } catch (_: Exception) {}
    }

    fun playSanityWhisperCue() {
        try {
            toneGenerator?.startTone(ToneGenerator.TONE_SUP_CONGESTION, 360)
        } catch (_: Exception) {}
    }

    fun playFirecrackerLure() {
        try {
            toneGenerator?.startTone(ToneGenerator.TONE_CDMA_HIGH_PBX_L, 280)
        } catch (_: Exception) {}
    }

    fun playWaterTapDrink() {
        try {
            toneGenerator?.startTone(ToneGenerator.TONE_PROP_ACK, 180)
        } catch (_: Exception) {}
    }

    fun playEnzoScream() {
        try {
            toneGenerator?.startTone(ToneGenerator.TONE_CDMA_ABBR_ALERT, 650)
        } catch (_: Exception) {}
    }

    fun playDistractWhistle() {
        try {
            toneGenerator?.startTone(ToneGenerator.TONE_SUP_PIP, 240)
        } catch (_: Exception) {}
    }

    fun playRadioStatic() {
        try {
            toneGenerator?.startTone(ToneGenerator.TONE_SUP_RADIO_NOTAVAIL, 320)
        } catch (_: Exception) {}
    }

    fun startMicMonitoring(
        scope: CoroutineScope,
        isMutedProvider: () -> Boolean,
        thresholdProvider: () -> Float,
        onDbUpdate: (dbPct: Float, isSpeaking: Boolean) -> Unit,
        onScreamDetected: () -> Unit
    ) {
        stopMicMonitoring()
        voiceJob = scope.launch(Dispatchers.IO) {
            val sampleRate = 8000
            val channelConfig = AudioFormat.CHANNEL_IN_MONO
            val audioFormat = AudioFormat.ENCODING_PCM_16BIT
            val bufferSize = AudioRecord.getMinBufferSize(sampleRate, channelConfig, audioFormat)
            if (bufferSize <= 0) return@launch

            try {
                audioRecord = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    channelConfig,
                    audioFormat,
                    bufferSize
                )
                if (audioRecord?.state != AudioRecord.STATE_INITIALIZED) return@launch

                audioRecord?.startRecording()
                val buffer = ShortArray(bufferSize)
                var warmUpFrames = 10
                var loudFrames = 0

                while (isActive) {
                    if (isMutedProvider()) {
                        onDbUpdate(0f, false)
                        delay(200)
                        continue
                    }
                    val read = audioRecord?.read(buffer, 0, bufferSize) ?: 0
                    if (read > 0) {
                        var maxAmp = 0f
                        for (i in 0 until read) {
                            val v = abs(buffer[i].toInt()).toFloat()
                            if (v > maxAmp) maxAmp = v
                        }
                        val pct = ((maxAmp / 32767f) * 100f).coerceIn(0f, 100f)
                        onDbUpdate(pct, pct > 14f)

                        if (warmUpFrames > 0) {
                            warmUpFrames--
                        } else if (pct > thresholdProvider()) {
                            loudFrames++
                            if (loudFrames >= 3) {
                                onScreamDetected()
                                loudFrames = 0
                                delay(1500)
                            }
                        } else {
                            loudFrames = maxOf(0, loudFrames - 1)
                        }
                    }
                    delay(110)
                }
            } catch (_: SecurityException) {
            } catch (_: Exception) {
            } finally {
                stopAudioRecordSafely()
            }
        }
    }

    fun stopMicMonitoring() {
        voiceJob?.cancel()
        voiceJob = null
        stopAudioRecordSafely()
    }

    private fun stopAudioRecordSafely() {
        try {
            audioRecord?.stop()
            audioRecord?.release()
        } catch (_: Exception) {}
        audioRecord = null
    }

    fun release() {
        stopMicMonitoring()
        try {
            tts?.shutdown()
            toneGenerator?.release()
        } catch (_: Exception) {}
    }
}
