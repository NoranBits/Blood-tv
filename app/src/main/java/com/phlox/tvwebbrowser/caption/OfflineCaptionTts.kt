package com.phlox.tvwebbrowser.caption

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.phlox.tvwebbrowser.Config
import java.util.ArrayDeque
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/** Android TTS bound to the installed Sherpa-ONNX Piper Anna engine. */
class OfflineCaptionTts(context: Context) : TextToSpeech.OnInitListener, CaptionBridgeHost {
    enum class Status { READY, DISABLED, INITIALIZING, UNAVAILABLE, VOICE_UNAVAILABLE }

    companion object {
        private const val TAG = "OfflineCaptionTts"
        const val ENGINE_PACKAGE = "com.k2fsa.sherpa.onnx.tts.engine"
        const val LOCALE = "hu-HU"
        private const val MAX_QUEUE = 4
        private const val MIN_MIX_MS = 800L
        // Precompiled regex avoids per-caption allocation on the synthesis path.
        private val SPACE_REGEX = Regex("""\s+""")

        /** Accepts language-only Hungarian locales (hu / hun / hu-HU) exposed by Sherpa-ONNX Anna. */
        fun isHungarianLocale(locale: Locale?): Boolean {
            if (locale == null) return false
            val lang = locale.language.lowercase(Locale.ROOT)
            val iso3 = try {
                locale.isO3Language.lowercase(Locale.ROOT)
            } catch (_: Exception) {
                ""
            }
            return lang == "hu" || lang == "hun" || iso3 == "hun"
        }
    }

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("main.xml", Context.MODE_PRIVATE)
    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile var onOriginalMix: ((Int?) -> Unit)? = null
    @Volatile private var mixing = false
    @Volatile private var restoreScheduled = false
    private var mixingStartedAtMs = 0L
    private var originalPercent = 75

    private val engineAvailable = appContext.packageManager?.let {
        it.queryIntentServices(
            android.content.Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE),
            0
        ).any { resolve -> resolve.serviceInfo?.packageName == ENGINE_PACKAGE }
    } ?: false
    private var engine: TextToSpeech? =
        if (engineAvailable) TextToSpeech(appContext, this, ENGINE_PACKAGE) else null
    @Volatile private var ready = false
    @Volatile private var enabled = false
    @Volatile private var volume = 1f
    @Volatile private var voicePreference = "anna"
    @Volatile private var voiceUnavailable = false
    private data class Utterance(val text: String, val generation: Long, val enqueuedAtMs: Long)
    private val queue = ArrayDeque<Utterance>()
    private var utterance = 0
    private fun traceSpeech() = utterance <= 12 || utterance % 100 == 0
    private val initStartedAtMs = SystemClock.elapsedRealtime()
    private val initCompleted = AtomicBoolean(false)
    private val utteranceSpeakStartMs = ConcurrentHashMap<String, Long>()
    private val droppedCount = AtomicInteger(0)
    @Volatile private var initSucceeded = false
    @Volatile private var speaking = false
    @Volatile private var activeText: String? = null
    @Volatile private var finalUtteranceId: String? = null
    private data class RecentCue(val positionMs: Long, val text: String)
    private val recentCueTexts = java.util.ArrayDeque<RecentCue>()
    @Volatile private var generation = 0L

    init {
        enabled = prefs.getBoolean(Config.CAPTION_TTS_ENABLED_KEY, false)
        originalPercent = prefs.getInt(Config.CAPTION_ORIGINAL_VOLUME_KEY, 75).coerceIn(0, 100)
        volume = prefs.getInt(Config.CAPTION_TTS_VOLUME_KEY, 100).coerceIn(0, 100) / 100f
        voicePreference = prefs.getString(Config.CAPTION_TTS_VOICE_KEY, "anna")
            ?.lowercase(Locale.ROOT)
            ?.takeIf { it == "imre" } ?: "anna"
    }

    override fun onInit(status: Int) {
        val tts = engine
        if (status != TextToSpeech.SUCCESS || tts == null) {
            ready = false
            voiceUnavailable = true
            initSucceeded = false
            Log.w(TAG, "TTS init failed (status=$status, engineNull=${tts == null})")
            return
        }
        // Prevent duplicate listener registration or re-initialization if onInit fires twice.
        if (!initCompleted.compareAndSet(false, true)) return

        // Use language-only Locale("hu") first so Sherpa-ONNX does not re-initialize on hu-HU -> hu.
        val langResult = tts.setLanguage(Locale("hu"))
        initSucceeded = langResult >= TextToSpeech.LANG_AVAILABLE
        if (initSucceeded) {
            applyVoicePreference()
            Log.i(
                TAG,
                "TTS initialized in ${SystemClock.elapsedRealtime() - initStartedAtMs}ms " +
                    "(langResult=$langResult, voice=${tts.voice?.name}, locale=${tts.voice?.locale}, ready=$ready)"
            )
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    val started = utteranceId?.let { utteranceSpeakStartMs[it] } ?: return
                    mainHandler.post {
                        if (utteranceSpeakStartMs.containsKey(utteranceId)) {
                            if (!mixing) {
                                mixing = true
                                restoreScheduled = false
                                mixingStartedAtMs = SystemClock.elapsedRealtime()
                                onOriginalMix?.invoke(originalPercent)
                            }
                        }
                    }
                    if (traceSpeech()) Log.d(TAG, "onStart id=$utteranceId latency=${SystemClock.elapsedRealtime() - started}ms")
                }
                override fun onDone(utteranceId: String?) {
                    val started = utteranceId?.let { utteranceSpeakStartMs.remove(it) }
                    if (started == null) return
                    if (traceSpeech()) {
                        Log.d(TAG, "utterance done id=$utteranceId total=${SystemClock.elapsedRealtime() - started}ms dropped=${droppedCount.get()}")
                    }
                    val isLast = synchronized(queue) {
                        if (utteranceSpeakStartMs.isEmpty()) {
                            speaking = false
                            activeText = null
                            finalUtteranceId = null
                            true
                        } else {
                            false
                        }
                    }
                    applyAdaptiveSpeechRate(synchronized(queue) { utteranceSpeakStartMs.size })
                    if (isLast) restoreMusicVolume()
                }
                override fun onStop(utteranceId: String?, interrupted: Boolean) {
                    utteranceId?.let { utteranceSpeakStartMs.remove(it) }
                    if (traceSpeech()) Log.d(TAG, "utterance stop id=$utteranceId interrupted=$interrupted")
                    val isLast = synchronized(queue) {
                        speaking = false
                        activeText = null
                        if (interrupted) {
                            queue.clear()
                            finalUtteranceId = null
                            utteranceSpeakStartMs.clear()
                            true
                        } else {
                            utteranceSpeakStartMs.isEmpty()
                        }
                    }
                    applyAdaptiveSpeechRate(synchronized(queue) { utteranceSpeakStartMs.size })
                    if (isLast) restoreMusicVolume()
                }
                override fun onError(utteranceId: String?) {
                    utteranceId?.let { utteranceSpeakStartMs.remove(it) } ?: return
                    ready = false
                    voiceUnavailable = true
                    Log.w(TAG, "utterance error id=$utteranceId")
                    synchronized(queue) {
                        speaking = false
                        activeText = null
                        queue.clear()
                        finalUtteranceId = null
                    }
                    restoreMusicVolume()
                }
            })
        } else {
            ready = false
            voiceUnavailable = true
            Log.w(TAG, "Hungarian locale unavailable on $ENGINE_PACKAGE (langResult=$langResult)")
        }
    }

    fun speak(text: String) {
        val normalized = text.replace(SPACE_REGEX, " ").trim().take(240)
        if (!enabled || !ready || normalized.isEmpty()) return
        val now = SystemClock.elapsedRealtime()
        synchronized(queue) {
            for (chunk in CaptionProcessor.splitForSpeech(normalized).take(MAX_QUEUE)) {
                if (queue.size >= MAX_QUEUE) {
                    queue.removeFirst()
                    droppedCount.incrementAndGet()
                }
                if (queue.none { it.text == chunk && it.generation == generation }) {
                    queue.addLast(Utterance(chunk, generation, now))
                }
            }
            if (!speaking) mainHandler.post(::speakNext)
        }
    }

    fun stop() {
        synchronized(queue) {
            generation++
            utteranceSpeakStartMs.clear()
            queue.clear()
            recentCueTexts.clear()
            activeText = null
            finalUtteranceId = null
            engine?.stop()
            speaking = false
        }
        restoreMusicVolume()
    }

    /** Invalidates the active page/tab queue before navigation or a media seek. */
    fun invalidate() = stop()

    override fun setCaptionCues(cues: List<CaptionCue>) {
        if (!enabled || !ready) return
        val deduplicated = CaptionProcessor.deduplicate(cues)
        applyAdaptiveSpeechRate(deduplicated.size + synchronized(queue) { utteranceSpeakStartMs.size })
        for (cue in deduplicated) {
            val text = CaptionProcessor.normalizeText(cue.text).take(240)
            while (recentCueTexts.peekFirst()?.let { cue.startMs - it.positionMs > 60_000 } == true) {
                recentCueTexts.removeFirst()
            }
            val duplicate = recentCueTexts.any {
                it.text == text && kotlin.math.abs(it.positionMs - cue.startMs) < 8_000
            }
            if (duplicate) continue
            recentCueTexts.addLast(RecentCue(cue.startMs, text))
            while (recentCueTexts.size > 64) recentCueTexts.removeFirst()
            val chunks = CaptionProcessor.splitForSpeech(text).take(MAX_QUEUE)
            for (chunk in chunks) {
                val params = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume) }
                val id = "tvbro-caption-${++utterance}"
                utteranceSpeakStartMs[id] = SystemClock.elapsedRealtime()
                val mode = synchronized(queue) {
                    val nextMode = if (!speaking) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
                    speaking = true
                    activeText = chunk
                    nextMode
                }
                val result = runCatching { engine?.speak(chunk, mode, params, id) }.getOrNull()
                if (traceSpeech() || result != TextToSpeech.SUCCESS) {
                    Log.d(TAG, "batch cue id=$id result=$result len=${chunk.length}")
                }
                if (result != TextToSpeech.SUCCESS) {
                    utteranceSpeakStartMs.remove(id)
                    ready = false
                    voiceUnavailable = true
                    synchronized(queue) {
                        utteranceSpeakStartMs.clear()
                        activeText = null
                        speaking = false
                    }
                    restoreMusicVolume()
                    return
                }
            }
        }
    }

    override fun resetForSeek(positionMs: Long) {
        invalidate()
    }

    override fun pause() = stop()

    fun setEnabled(value: Boolean) {
        enabled = value
        if (!value) stop()
    }

    fun setVolume(percent: Int) {
        volume = percent.coerceIn(0, 100) / 100f
    }

    fun setVoicePreference(value: String) {
        voicePreference = if (value.lowercase(Locale.ROOT) == "imre") "imre" else "anna"
        applyVoicePreference()
    }

    val status: Status
        get() = when {
            !engineAvailable -> Status.UNAVAILABLE
            voiceUnavailable -> Status.VOICE_UNAVAILABLE
            !ready -> Status.INITIALIZING
            !enabled -> Status.DISABLED
            else -> Status.READY
        }

    val available: Boolean get() = engineAvailable

    fun shutdown() {
        stop()
        engine?.shutdown()
        engine = null
    }

    fun setOriginalPercent(value: Int) {
        originalPercent = value.coerceIn(0, 100)
        if (mixing) onOriginalMix?.invoke(originalPercent)
    }

    private fun restoreMusicVolume() {
        mainHandler.post {
            if (!mixing || restoreScheduled) return@post
            val elapsed = SystemClock.elapsedRealtime() - mixingStartedAtMs
            val remaining = MIN_MIX_MS - elapsed
            if (remaining > 0) {
                restoreScheduled = true
                mainHandler.postDelayed({
                    restoreScheduled = false
                    if (mixing && !speaking) {
                        mixing = false
                        onOriginalMix?.invoke(null)
                    }
                }, remaining)
            } else if (!speaking) {
                mixing = false
                onOriginalMix?.invoke(null)
            }
        }
    }

    private fun applyAdaptiveSpeechRate(backlog: Int) {
        val rate = when {
            backlog >= 30 -> 2.00f
            backlog >= 15 -> 1.80f
            backlog >= 8 -> 1.55f
            else -> 1.10f
        }
        engine?.setSpeechRate(rate)
    }

    private fun speakNext() {
        val text = synchronized(queue) {
            if (!enabled || !ready || speaking) return
            val next = if (queue.isEmpty()) null else queue.removeFirst()
            next?.takeIf { it.generation == generation }
        } ?: return
        val utteranceText = text.text
        val params = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume) }
        val id = "tvbro-caption-${++utterance}"
        utteranceSpeakStartMs[id] = SystemClock.elapsedRealtime()
        if (traceSpeech()) Log.d(TAG, "enqueue->speak id=$id wait=${SystemClock.elapsedRealtime() - text.enqueuedAtMs}ms len=${utteranceText.length}")
        synchronized(queue) {
            speaking = true
            activeText = utteranceText
        }
        val result = runCatching { engine?.speak(utteranceText, TextToSpeech.QUEUE_ADD, params, id) }.getOrNull()
        if (traceSpeech() || result != TextToSpeech.SUCCESS) Log.d(TAG, "speak id=$id result=$result")
        if (result != TextToSpeech.SUCCESS) {
            ready = false
            voiceUnavailable = true
            utteranceSpeakStartMs.remove(id)
            synchronized(queue) {
                queue.clear()
                activeText = null
                speaking = false
            }
            restoreMusicVolume()
        }
    }

    private fun applyVoicePreference() {
        val tts = engine ?: return
        val pref = voicePreference
        val voices = try {
            tts.voices?.toList().orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
        val local = voices.filter { isHungarianLocale(it.locale) && !it.isNetworkConnectionRequired }
        val current = runCatching { tts.voice }.getOrNull()
        val match = local.firstOrNull { it.name.contains(pref, ignoreCase = true) }
            ?: local.singleOrNull()?.takeIf { it.name == current?.name && !it.name.contains("imre", ignoreCase = true) && pref == "anna" }
        val selected = runCatching {
            initSucceeded && match != null && tts.setVoice(match) == TextToSpeech.SUCCESS &&
                tts.voice?.let { it.name == match.name && isHungarianLocale(it.locale) && !it.isNetworkConnectionRequired } == true
        }.getOrDefault(false)
        if (selected) applyAdaptiveSpeechRate(0)
        ready = selected
        voiceUnavailable = !selected
        Log.i(TAG, "Offline Hungarian voice verified=$selected candidates=${local.size}")
    }
}
