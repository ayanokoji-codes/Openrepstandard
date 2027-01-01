package com.example.engine

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * On-device Voice Coach powered by Android TextToSpeech + subtle ToneGenerator chimes.
 * Zero network, zero API key, 100% local.
 */
class VoiceCoach(context: Context) : TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var toneGenerator: ToneGenerator? = null
    private var isReady = false
    var isMuted: Boolean = false
    var chimesEnabled: Boolean = true
    private var lastWarningSpokenAtMs = 0L

    init {
        try {
            tts = TextToSpeech(context.applicationContext, this)
        } catch (_: Exception) {
            tts = null
        }
        try {
            toneGenerator = ToneGenerator(AudioManager.STREAM_MUSIC, 65)
        } catch (_: Exception) {
            toneGenerator = null
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val res = tts?.setLanguage(Locale.US)
            isReady = res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED
            tts?.setSpeechRate(1.08f)
        }
    }

    fun speakRep(repNumber: Int) {
        speak(repNumber.toString(), flush = true)
    }

    /**
     * Announces completed rep plus optional remaining-rep pacing cue.
     */
    fun speakRepWithPacing(
        repNumber: Int,
        remainingInSet: Int?,
        announceRemaining: Boolean
    ) {
        if (announceRemaining && remainingInSet != null) {
            val cue = when {
                remainingInSet == 0 -> "$repNumber. Set complete"
                remainingInSet == 1 -> "$repNumber. Last rep"
                remainingInSet in 2..5 -> "$repNumber. $remainingInSet left"
                else -> "$repNumber"
            }
            speak(cue, flush = true)
        } else {
            speak(repNumber.toString(), flush = true)
        }
    }

    fun playTempoChime() {
        if (isMuted || !chimesEnabled) return
        try {
            toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP, 70)
        } catch (_: Exception) {
        }
    }

    fun playRestChime(isStartingRest: Boolean) {
        if (isMuted || !chimesEnabled) return
        try {
            val tone = if (isStartingRest) ToneGenerator.TONE_PROP_ACK else ToneGenerator.TONE_PROP_BEEP2
            toneGenerator?.startTone(tone, 140)
        } catch (_: Exception) {
        }
    }

    fun speakWarning(message: String) {
        val now = System.currentTimeMillis()
        if (now - lastWarningSpokenAtMs < 3500L) return
        lastWarningSpokenAtMs = now
        speak(message, flush = false)
    }

    fun speakCoachCue(cue: String, flush: Boolean = true) {
        speak(cue, flush = flush)
    }

    private fun speak(text: String, flush: Boolean) {
        if (isMuted || !isReady) return
        val mode = if (flush) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        tts?.speak(text, mode, null, "repforge_${System.nanoTime()}")
    }

    fun release() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        try {
            toneGenerator?.release()
        } catch (_: Exception) {
        }
        tts = null
        toneGenerator = null
        isReady = false
    }
}
