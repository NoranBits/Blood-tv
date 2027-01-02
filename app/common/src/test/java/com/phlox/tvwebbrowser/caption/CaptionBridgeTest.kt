package com.phlox.tvwebbrowser.caption

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptionBridgeTest {
    @Test
    fun originRestrictionAllowsOnlyYouTube() {
        assertTrue(CaptionOrigins.isYouTube("https://www.youtube.com/watch?v=fixture"))
        assertTrue(CaptionOrigins.isYouTube("https://m.youtube.com/watch?v=fixture"))
        assertTrue(CaptionOrigins.isYouTubeNavigation("https://accounts.google.com/o/oauth2"))
        assertTrue(CaptionOrigins.isYouTubeResource("https://rr1---sn.fixture.googlevideo.com/video"))
        assertTrue(CaptionOrigins.isYouTubeResource("https://yt3.ggpht.com/avatar"))
        assertTrue(!CaptionOrigins.isYouTubeNavigation("https://yt3.ggpht.com/avatar"))
        assertTrue(!CaptionOrigins.isYouTubeResource("http://yt3.ggpht.com/avatar"))
        assertTrue(!CaptionOrigins.isYouTubeResource("https://other.ggpht.com/avatar"))
        assertTrue(CaptionOrigins.isYouTubeResource("https://fonts.googleapis.com/css2?family=Roboto"))
        assertTrue(CaptionOrigins.isYouTubeResource("https://csp.withgoogle.com/csp/youtube_mobile/image"))
        assertTrue(CaptionOrigins.isYouTubeResource("https://www.google.com/js/th/test.js"))
        assertTrue(!CaptionOrigins.isYouTubeResource("https://www.google.com/search?q=test"))
        assertTrue(!CaptionOrigins.isYouTubeNavigation("https://fonts.googleapis.com/css2"))
        assertTrue(!CaptionOrigins.isYouTubeResource("https://evil.example.com/video"))
        assertTrue(!CaptionOrigins.isYouTube("https://example.com/watch?v=fixture"))
        assertTrue(!CaptionOrigins.isYouTube("https://notyoutube.com/watch?v=fixture"))
    }

    @Test
    fun hungarianLanguageTagsAcceptLanguageOnlyAndRegionalForms() {
        assertTrue(CaptionOrigins.isHungarianLanguageTag("hu"))
        assertTrue(CaptionOrigins.isHungarianLanguageTag("hun"))
        assertTrue(CaptionOrigins.isHungarianLanguageTag("hu-HU"))
        assertTrue(CaptionOrigins.isHungarianLanguageTag("hu_HU"))
        assertTrue(!CaptionOrigins.isHungarianLanguageTag("en-US"))
        assertTrue(!CaptionOrigins.isHungarianLanguageTag("de"))
        assertTrue(!CaptionOrigins.isHungarianLanguageTag(null))
        assertTrue(!CaptionOrigins.isHungarianLanguageTag(""))
    }

    @Test
    fun syntheticHungarianFixtureDeduplicatesAndDubsCurrentText() {
        val spoken = mutableListOf<String>()
        val bridge = CaptionBridge(onCaption = spoken::add)

        bridge.update(VisibleCaption("  Üdvözöllek a <b>világban</b>  ", 10.0, true))
        bridge.update(VisibleCaption("Üdvözöllek a világban", 10.2, true))
        bridge.update(VisibleCaption("Köszönöm a nézést.", 12.0, true))

        assertEquals(listOf("Üdvözöllek a világban", "Köszönöm a nézést."), spoken)
    }

    @Test
    fun pauseAndSeekResetDeduplication() {
        val spoken = mutableListOf<String>()
        val resets = mutableListOf<Int>()
        val bridge = CaptionBridge(onCaption = spoken::add, onReset = { resets += 1 })

        bridge.update(VisibleCaption("Folytatás", 20.0, true))
        bridge.update(VisibleCaption("Folytatás", 20.1, false))
        bridge.seek(40.0)
        bridge.update(VisibleCaption("Folytatás", 40.1, true))

        assertEquals(listOf("Folytatás", "Folytatás"), spoken)
        assertTrue(resets.size >= 2)
    }

    @Test
    fun navigationAndLargeJumpResetDeduplication() {
        val spoken = mutableListOf<String>()
        val bridge = CaptionBridge(onCaption = spoken::add)

        bridge.update(VisibleCaption("Első felirat", 1.0, true))
        bridge.update(VisibleCaption("Első felirat", 20.0, true))
        bridge.reset()
        bridge.update(VisibleCaption("Első felirat", 20.1, true))

        assertEquals(listOf("Első felirat", "Első felirat", "Első felirat"), spoken)
    }

    @Test
    fun longCaptionSplitsAtSentenceOrWordBoundary() {
        val chunks = CaptionProcessor.splitForSpeech(
            "Ez egy hosszabb magyar felirat. A folytatása új mondatként kerül kimondásra.",
            maxChunkChars = 36
        )

        assertTrue(chunks.size >= 2)
        assertTrue(chunks.all { it.length <= 36 })
        assertEquals("Ez egy hosszabb magyar felirat.", chunks.first())
    }
}
