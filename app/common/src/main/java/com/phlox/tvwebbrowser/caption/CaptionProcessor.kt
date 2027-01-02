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
}
