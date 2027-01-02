package com.phlox.tvwebbrowser.caption

import android.webkit.JavascriptInterface
import android.os.Handler
import android.os.Looper
import org.json.JSONArray

/** Native owner of the YouTube visible-caption and TTS bridge. */
class CaptionJsInterface(
    private val host: CaptionBridgeHost = object : CaptionBridgeHost {
        override fun setCaptionCues(cues: List<CaptionCue>) = Unit
        override fun resetForSeek(positionMs: Long) = Unit
        override fun pause() = Unit
    },
    private val currentUrl: () -> String?,
) {
    data class CaptionStatusSnapshot(
        val status: String,
        val detail: String,
        val navigationGeneration: Long,
    )

    companion object {
        // Precompiled regexes eliminate repeated pattern compilation on the hot JS-bridge thread.
        private val TAG_REGEX = Regex("""<[^>]*>""")
        private val CTRL_REGEX = Regex("""[\u0000-\u001F\u007F]+""")
        private val SPACE_REGEX = Regex("""\s+""")
    }

    // Volatile because @JavascriptInterface methods execute on WebView's JavaBridge thread
    // while resets may also be invoked from the main thread.
    @Volatile private var lastRawText: String? = null
    @Volatile private var lastCueText: String? = null
    @Volatile private var pendingCueText: String? = null
    @Volatile private var pendingCueGeneration: Long = -1
    @Volatile private var pendingCuePositionMs: Long = 0
    @Volatile private var pendingCueUrl: String? = null
    private val cueHandler = Handler(Looper.getMainLooper())
    private var pendingCueRunnable: Runnable? = null
    @Volatile private var generation: Long = 0
    val currentGeneration: Long get() = generation
    @Volatile private var statusSnapshot =
        CaptionStatusSnapshot("unknown", "Waiting for YouTube captions", 0)
    @Volatile private var verifiedUrl: String? = null

    @JavascriptInterface
    fun reportCaptionStatus(status: String, detail: String, navigationGeneration: Long) {
        if (navigationGeneration != generation) return
        val url = currentUrl()
        if (status == "hu_verified") {
            verifiedUrl = url
            statusSnapshot = CaptionStatusSnapshot(status, detail, navigationGeneration)
            return
        }
        val actualLanguageChange = status == "unverified" &&
            (detail.contains("Track changed", ignoreCase = true) ||
                detail.contains("removed", ignoreCase = true) ||
                detail.contains("language", ignoreCase = true))
        if (statusSnapshot.status == "hu_verified" && !actualLanguageChange &&
            (status == "unknown" || status == "unverified" || status == "translation_unavailable" ||
                status == "captions_unavailable" || status == "selecting")) {
            // Menu closure and temporary selection states must not erase positive caption-specific
            // verification for this document/generation.
            return
        }
        if (actualLanguageChange || status == "captions_unavailable") {
            verifiedUrl = null
            lastRawText = null
            lastCueText = null
            cancelPendingCue()
            host.resetForSeek(0)
        }
        statusSnapshot = CaptionStatusSnapshot(status, detail, navigationGeneration)
    }

    @JavascriptInterface
    fun captionStatus(): String {
        val snapshot = statusSnapshot
        return "${snapshot.status}|${snapshot.detail}|${snapshot.navigationGeneration}"
    }

    private fun cancelPendingCue() {
        pendingCueRunnable?.let(cueHandler::removeCallbacks)
        pendingCueRunnable = null
        pendingCueText = null
        pendingCueGeneration = -1
        pendingCuePositionMs = 0
        pendingCueUrl = null
    }

    @JavascriptInterface
    fun reportVisibleCaption(text: String, positionSeconds: Double, playing: Boolean, navigationGeneration: Long) {
        if (navigationGeneration != generation) return
        val url = currentUrl() ?: return
        if (!CaptionOrigins.isYouTube(url)) {
            host.resetForSeek(0)
            lastRawText = null
            lastCueText = null
            cancelPendingCue()
            return
        }
        if (!playing) {
            host.pause()
            lastRawText = null
            lastCueText = null
            cancelPendingCue()
            return
        }
        if (statusSnapshot.status != "hu_verified" || statusSnapshot.navigationGeneration != generation) return
        if (verifiedUrl != null && verifiedUrl != url) return
        // Fast-path dedupe before running regex normalization.
        if (text == lastRawText) return
        lastRawText = text
        val normalized = text
            .replace(TAG_REGEX, " ")
            .replace(CTRL_REGEX, " ")
            .replace(SPACE_REGEX, " ")
            .trim()
            .take(240)
        if (normalized.isEmpty() || normalized == lastCueText) return
        val positionMs = (positionSeconds * 1000).toLong().coerceAtLeast(0)
        if (normalized == pendingCueText) return

        pendingCueRunnable?.let(cueHandler::removeCallbacks)
        pendingCueText = normalized
        pendingCueGeneration = navigationGeneration
        pendingCuePositionMs = positionMs
        pendingCueUrl = url
        val runnable = Runnable {
            if (pendingCueText != normalized ||
                pendingCueGeneration != navigationGeneration ||
                pendingCueUrl != currentUrl()) return@Runnable
            if (statusSnapshot.status != "hu_verified" ||
                statusSnapshot.navigationGeneration != generation) return@Runnable
            pendingCueRunnable = null
            pendingCueText = null
            pendingCueGeneration = -1
            pendingCueUrl = null
            lastCueText = normalized
            host.setCaptionCues(listOf(
                CaptionCue(pendingCuePositionMs, pendingCuePositionMs + 1500, normalized, navigationGeneration)
            ))
        }
        pendingCueRunnable = runnable
        cueHandler.postDelayed(runnable, 650)
    }

    @JavascriptInterface
    fun reportCaptionBatch(batchJson: String, navigationGeneration: Long) {
        if (navigationGeneration != generation) return
        val url = currentUrl() ?: return
        if (!CaptionOrigins.isYouTube(url)) return
        if (statusSnapshot.status != "hu_verified" || statusSnapshot.navigationGeneration != generation) return
        val batch = runCatching { JSONArray(batchJson) }.getOrNull() ?: return
        val cues = ArrayList<CaptionCue>(batch.length().coerceAtMost(5000))
        for (i in 0 until batch.length()) {
            val row = batch.optJSONArray(i) ?: continue
            val startMs = row.optLong(0, 0).coerceAtLeast(0)
            val endMs = row.optLong(1, startMs).coerceAtLeast(startMs)
            val text = row.optString(2)
                .replace(TAG_REGEX, " ")
                .replace(CTRL_REGEX, " ")
                .replace(SPACE_REGEX, " ")
                .trim()
                .take(240)
            if (text.isNotEmpty()) cues += CaptionCue(startMs, endMs, text, navigationGeneration)
        }
        if (cues.isNotEmpty()) host.setCaptionCues(cues)
    }

    @JavascriptInterface
    fun resetVisibleCaptions(navigationGeneration: Long) {
        if (navigationGeneration != generation) return
        lastRawText = null
        lastCueText = null
        cancelPendingCue()
        host.resetForSeek(0)
    }

    @JavascriptInterface
    fun resetVisibleCaptions() {
        lastRawText = null
        lastCueText = null
        cancelPendingCue()
        host.resetForSeek(0)
    }

    @JavascriptInterface
    fun seekReset(positionSeconds: Double, navigationGeneration: Long) {
        if (navigationGeneration != generation) return
        val url = currentUrl() ?: return
        if (!CaptionOrigins.isYouTube(url)) return
        lastRawText = null
        lastCueText = null
        cancelPendingCue()
        host.resetForSeek((positionSeconds * 1000).toLong().coerceAtLeast(0))
    }

    @JavascriptInterface
    fun navigationStarted(navigationGeneration: Long) {
        generation = navigationGeneration
        verifiedUrl = null
        statusSnapshot = CaptionStatusSnapshot("unknown", "Waiting for YouTube captions", generation)
        lastRawText = null
        lastCueText = null
        cancelPendingCue()
        host.resetForSeek(0)
    }

    @JavascriptInterface
    fun navigationFinished(navigationGeneration: Long) {
        generation = navigationGeneration
        verifiedUrl = null
        statusSnapshot = CaptionStatusSnapshot("unknown", "Waiting for YouTube captions", generation)
        lastRawText = null
        lastCueText = null
        cancelPendingCue()
        host.resetForSeek(0)
    }
}
