package com.phlox.tvwebbrowser.caption

object CaptionProcessor {
    fun normalizeText(text: String): String = text
        .replace(Regex("""<[^>]*>"""), " ")
        .replace(Regex("""&nbsp;|&#160;"""), " ")
        .replace(Regex("""&amp;"""), "&")
        .replace(Regex("""&lt;"""), "<")
        .replace(Regex("""&gt;"""), ">")
        .replace(Regex("""[\u0000-\u001F\u007F]+"""), " ")
        .replace(Regex("""\s+"""), " ")
        .trim()

    fun deduplicate(cues: List<CaptionCue>): List<CaptionCue> {
        val result = ArrayList<CaptionCue>(cues.size)
        var previousText: String? = null
        var previousEnd = 0L
        for (cue in cues.sortedWith(compareBy<CaptionCue> { it.startMs }.thenBy { it.endMs })) {
            val repeat = cue.text == previousText && cue.startMs <= previousEnd + 300
            if (!repeat) result += cue
            previousText = cue.text
            previousEnd = maxOf(previousEnd, cue.endMs)
        }
        return result
    }

    fun splitForSpeech(text: String, maxChunkChars: Int = 110): List<String> {
        val normalized = normalizeText(text)
        if (normalized.isEmpty()) return emptyList()
        val limit = maxChunkChars.coerceAtLeast(40)
        if (normalized.length <= limit) return listOf(normalized)

        val chunks = ArrayList<String>()
        var remaining = normalized
        while (remaining.length > limit) {
            var cut = -1
            val sentenceEnd = Regex("""[.!?;]\s""").findAll(remaining.substring(0, limit)).lastOrNull()?.range?.last
            if (sentenceEnd != null && sentenceEnd >= 20) {
                cut = sentenceEnd + 1
            } else {
                cut = remaining.lastIndexOf(' ', limit)
                if (cut < 20) cut = limit
            }
            val chunk = remaining.substring(0, cut).trim()
            if (chunk.isNotEmpty()) chunks += chunk
            remaining = remaining.substring(cut).trimStart()
        }
        if (remaining.isNotEmpty()) chunks += remaining
        return chunks
    }
}
