package com.example.ui

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.sin

object SoundPlayer {
    private const val SAMPLE_RATE = 22050
    private val scope = CoroutineScope(Dispatchers.IO)

    var isMuted = false

    // Plays a soothing, soft sine wave chime with smooth exponential/linear decay envelope
    private fun playSynthTone(frequency: Double, durationMs: Int, volume: Float = 0.4f) {
        if (isMuted) return
        scope.launch {
            try {
                val numSamples = (SAMPLE_RATE * (durationMs / 1000.0)).toInt()
                val buffer = ShortArray(numSamples)
                
                for (i in 0 until numSamples) {
                    val t = i.toDouble() / SAMPLE_RATE
                    // Base sine wave
                    val sine = sin(2.0 * Math.PI * frequency * t)
                    
                    // Smooth ADSR (Linear Attack and Decay envelope)
                    val progress = i.toFloat() / numSamples
                    val envelope = if (progress < 0.05f) {
                        progress / 0.05f // Attack phase (first 5%)
                    } else {
                        1.0f - (progress - 0.05f) / 0.95f // Decay phase (remaining 95%)
                    }
                    
                    // Apply volume and envelope
                    val sample = (sine * Short.MAX_VALUE * envelope * volume).toInt()
                    buffer[i] = sample.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }

                val audioTrack = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(buffer.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                audioTrack.write(buffer, 0, buffer.size)
                audioTrack.play()
                
                // Release AudioTrack after playback finishes
                kotlinx.coroutines.delay(durationMs.toLong() + 100)
                audioTrack.stop()
                audioTrack.release()
            } catch (e: Exception) {
                Log.e("SoundPlayer", "Error playing synth tone", e)
            }
        }
    }

    // A beautiful, gentle tap sound (like a physical water bubble / glass block tap)
    fun playClickSound() {
        // Soft frequency at 440Hz (A4) with short decay (80ms)
        playSynthTone(frequency = 440.0, durationMs = 80, volume = 0.25f)
    }

    // A gorgeous, soothing C-major harmonic chord progression
    fun playSuccessSound() {
        scope.launch {
            // Harmonic arpeggio: C5 (523Hz) -> E5 (659Hz) -> G5 (784Hz) -> C6 (1046Hz)
            playSynthTone(frequency = 523.25, durationMs = 350, volume = 0.2f)
            kotlinx.coroutines.delay(80)
            playSynthTone(frequency = 659.25, durationMs = 350, volume = 0.2f)
            kotlinx.coroutines.delay(80)
            playSynthTone(frequency = 784.00, durationMs = 350, volume = 0.2f)
            kotlinx.coroutines.delay(80)
            playSynthTone(frequency = 1046.50, durationMs = 450, volume = 0.25f)
        }
    }

    // A warm double-chime confirming a verify action (A4 -> C#5)
    fun playVerifySound() {
        scope.launch {
            playSynthTone(frequency = 440.00, durationMs = 200, volume = 0.22f)
            kotlinx.coroutines.delay(90)
            playSynthTone(frequency = 554.37, durationMs = 280, volume = 0.25f)
        }
    }
}
