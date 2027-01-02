package com.phlox.tvwebbrowser.caption

import java.net.URI
import kotlin.math.abs

data class CaptionCue(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val navigationGeneration: Long = 0,
)

data class VisibleCaption(
    val text: String,
    val positionSeconds: Double,
    val playing: Boolean,
)

/** Stable handoff from the YouTube page bridge to the TTS owner. */
interface CaptionBridgeHost {
    fun setCaptionCues(cues: List<CaptionCue>)
    fun resetForSeek(positionMs: Long)
    fun pause()
}

object CaptionOrigins {
    fun isYouTubeNavigation(url: String?): Boolean {
        val host = hostOf(url) ?: return false
        return host == "youtube.com" || host.endsWith(".youtube.com") ||
            host == "youtu.be" || host.endsWith(".youtu.be") ||
            host == "accounts.google.com" ||
            host == "accounts.youtube.com"
    }

    fun isYouTubeResource(url: String?): Boolean {
        val parsed = uriOf(url) ?: return false
        val host = parsed.host?.lowercase() ?: return false
        val path = parsed.rawPath.orEmpty()
        return isYouTubeNavigation(url) ||
            host == "googlevideo.com" || host.endsWith(".googlevideo.com") ||
            host == "gstatic.com" || host.endsWith(".gstatic.com") ||
            host == "ytimg.com" || host.endsWith(".ytimg.com") ||
            host == "googleusercontent.com" || host.endsWith(".googleusercontent.com") ||
            // Observed legitimate YouTube mobile/TV assets; keeps other Google domains blocked.
            (host == "yt3.ggpht.com" && parsed.scheme.equals("https", true) && parsed.port in setOf(-1, 443)) ||
            host == "fonts.googleapis.com" ||
            host == "csp.withgoogle.com" ||
            (host == "www.google.com" && path.startsWith("/js/th/"))
    }

    fun isHungarianLanguageTag(tag: String?): Boolean {
        val primary = tag?.trim()?.lowercase()?.split('-', '_')?.firstOrNull() ?: return false
        return primary == "hu" || primary == "hun"
    }

    fun isYouTube(url: String?): Boolean {
        val host = hostOf(url) ?: return false
        return host == "youtube.com" || host.endsWith(".youtube.com") ||
            host == "youtu.be" || host.endsWith(".youtu.be")
    }

    private fun hostOf(url: String?): String? = uriOf(url)?.host?.lowercase()

    private fun uriOf(url: String?): URI? = url?.let {
        try {
            URI(it)
        } catch (_: Exception) {
            null
        }
    }
}

class CaptionBridge(
    private val onCaption: (String) -> Unit,
    private val onReset: () -> Unit = {},
    private val maxChars: Int = 240,
) {
    private var lastText: String? = null
    private var lastPosition = 0.0

    fun update(caption: VisibleCaption) {
        val text = normalize(caption.text).take(maxChars)
        val jumped = abs(caption.positionSeconds - lastPosition) > 1.5
        if (jumped) reset()
        lastPosition = caption.positionSeconds
        if (!caption.playing || text.isEmpty()) {
            reset()
            return
        }
        if (text == lastText) return
        lastText = text
        onCaption(text)
    }

    fun reset() {
        lastText = null
        onReset()
    }

    fun seek(positionSeconds: Double) {
        lastPosition = positionSeconds
        reset()
    }

    private fun normalize(text: String): String =
        text.replace(Regex("""<[^>]*>"""), " ")
            .replace(Regex("""[\u0000-\u001F\u007F]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
}
