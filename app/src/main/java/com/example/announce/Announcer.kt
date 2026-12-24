package com.example.announce

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice

/**
 * Speaks with the phone's own text-to-speech engine, one announcement after another.
 * Other audio is lowered while it talks and restored once the queue is empty.
 *
 * The engine is only loaded when there's something to say, and released again after
 * [IDLE_MS] of quiet, so nothing stays running in the background.
 *
 * All state is confined to the main thread.
 */
class Announcer(context: Context) {
    private val ctx = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val audio = ctx.getSystemService(AudioManager::class.java)
    private val attrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANT)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(attrs)
        .build()

    private var tts: TextToSpeech? = null
    private var ready = false
    private val waiting = ArrayList<String>() // held until the engine has loaded
    private val active = HashSet<String>()    // utterances queued or being spoken
    private var nextId = 0
    private var generation = 0                // bumped to cancel delayed announcements
    private var lastFinishedAt = -JOIN_MS
    private val release = Runnable { releaseEngine() }

    /** Called each time the engine has loaded, e.g. to refresh the voice list. */
    var onReady: (() -> Unit)? = null

    /** Loads the engine ahead of time. */
    fun load() {
        if (tts != null) return
        lateinit var engine: TextToSpeech
        engine = TextToSpeech(ctx) { status -> main.post { onLoaded(engine, status) } }
        tts = engine
    }

    /** Queues [text] after [delayMs]. Anything that follows another announcement starts with "And". */
    fun speak(text: String, delayMs: Long = 0) {
        val gen = generation
        main.postDelayed({ if (gen == generation) enqueue(text) }, delayMs)
    }

    /** Drops the queue and says [text] straight away. */
    fun speakNow(text: String) {
        stop()
        enqueue(text)
    }

    fun stop() {
        generation++
        waiting.clear()
        active.clear()
        lastFinishedAt = -JOIN_MS
        tts?.stop()
        audio.abandonAudioFocusRequest(focus)
        releaseWhenIdle()
    }

    fun shutdown() {
        stop()
        releaseEngine()
    }

    /** Voices that are installed and work without internet. */
    fun offlineVoices(): List<Voice> =
        runCatching { tts?.takeIf { ready }?.voices }.getOrNull().orEmpty().filter {
            !it.isNetworkConnectionRequired && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features
        }

    fun currentVoiceName(): String? = runCatching { tts?.takeIf { ready }?.voice?.name }.getOrNull()

    private fun onLoaded(engine: TextToSpeech, status: Int) {
        if (engine !== tts) return // released again before it finished loading
        if (status != TextToSpeech.SUCCESS) {
            waiting.clear()
            releaseEngine()
            return
        }
        ready = true
        engine.setAudioAttributes(attrs)
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String) = Unit
            override fun onDone(id: String) = finished(id)
            @Deprecated("Deprecated in Java")
            override fun onError(id: String) = finished(id)
            override fun onError(id: String, errorCode: Int) = finished(id)
            override fun onStop(id: String, interrupted: Boolean) = finished(id)
        })
        onReady?.invoke()
        val queued = waiting.toList()
        waiting.clear()
        queued.forEach(::enqueue)
        releaseWhenIdle()
    }

    private fun enqueue(text: String) {
        main.removeCallbacks(release)
        val engine = tts
        if (engine == null || !ready) {
            waiting += text
            load()
            return
        }

        applySettings(engine)
        val followsAnother = active.isNotEmpty() || SystemClock.elapsedRealtime() - lastFinishedAt < JOIN_MS
        if (active.isEmpty()) audio.requestAudioFocus(focus)
        val id = "${nextId++}"
        active += id
        val spoken = if (followsAnother) Formatter.joined(text) else text
        if (engine.speak(spoken, TextToSpeech.QUEUE_ADD, null, id) != TextToSpeech.SUCCESS) finished(id)
    }

    private fun finished(id: String) {
        main.post {
            if (!active.remove(id) || active.isNotEmpty()) return@post
            lastFinishedAt = SystemClock.elapsedRealtime()
            audio.abandonAudioFocusRequest(focus)
            releaseWhenIdle()
        }
    }

    private fun applySettings(engine: TextToSpeech) {
        val wanted = Prefs.voice(ctx)
        if (wanted.isNotEmpty() && currentVoiceName() != wanted) {
            offlineVoices().firstOrNull { it.name == wanted }?.let { engine.voice = it }
        }
        engine.setSpeechRate(Prefs.rate(ctx))
        engine.setPitch(Prefs.pitch(ctx))
    }

    private fun releaseWhenIdle() {
        main.removeCallbacks(release)
        if (tts != null && active.isEmpty() && waiting.isEmpty()) main.postDelayed(release, IDLE_MS)
    }

    private fun releaseEngine() {
        main.removeCallbacks(release)
        tts?.shutdown()
        tts = null
        ready = false
    }

    private companion object {
        const val IDLE_MS = 60_000L
        /** An announcement this soon after the last one still counts as "in a row". */
        const val JOIN_MS = 2_000L
    }
}
