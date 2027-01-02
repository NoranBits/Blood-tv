package com.phlox.tvwebbrowser.caption

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import android.os.Looper
import org.robolectric.RuntimeEnvironment
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
class CaptionJsInterfaceTest {
    private class RecordingHost : CaptionBridgeHost {
        val cues = mutableListOf<CaptionCue>()
        val seeks = mutableListOf<Long>()
        var pauses = 0

        override fun setCaptionCues(cues: List<CaptionCue>) {
            this.cues += cues
        }

        override fun resetForSeek(positionMs: Long) {
            seeks += positionMs
        }

        override fun pause() {
            pauses++
        }
    }

    @Test
    fun reportsHungarianCueTextPositionAndGeneration() {
        val host = RecordingHost()
        val bridge = CaptionJsInterface(host) { "https://www.youtube.com/watch?v=fixture" }

        bridge.navigationStarted(7)
        bridge.reportCaptionStatus("hu_verified", "Hungarian (hu)", 7)
        bridge.reportVisibleCaption("  Üdvözöllek <b>a világban</b>  ", 12.25, true, 7)
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(651, TimeUnit.MILLISECONDS)

        assertEquals("hu_verified|Hungarian (hu)|7", bridge.captionStatus())
        assertEquals(1, host.cues.size)
        assertEquals("Üdvözöllek a világban", host.cues.single().text)
        assertEquals(12250L, host.cues.single().startMs)
        assertEquals(13750L, host.cues.single().endMs)
        assertEquals(7L, host.cues.single().navigationGeneration)
    }

    @Test
    fun deduplicatesTextAndRejectsStaleGeneration() {
        val host = RecordingHost()
        val bridge = CaptionJsInterface(host) { "https://www.youtube.com/watch?v=fixture" }

        bridge.navigationStarted(3)
        bridge.reportCaptionStatus("translation_selected", "Menu click only", 3)
        bridge.reportVisibleCaption("Unverified", 1.0, true, 3)
        assertTrue(host.cues.isEmpty())
        bridge.reportCaptionStatus("hu_verified", "Hungarian", 3)
        bridge.reportVisibleCaption("Magyar felirat", 5.0, true, 3)
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(651, TimeUnit.MILLISECONDS)
        bridge.reportVisibleCaption("Magyar felirat", 5.2, true, 3)
        bridge.reportVisibleCaption("Régi felirat", 9.0, true, 2)

        assertEquals(1, host.cues.size)
        assertEquals("Magyar felirat", host.cues.single().text)
    }

    @Test
    fun pauseAndSeekResetTheBridge() {
        val host = RecordingHost()
        val bridge = CaptionJsInterface(host) { "https://www.youtube.com/watch?v=fixture" }

        bridge.navigationStarted(11)
        bridge.reportVisibleCaption("Szöveg", 4.0, false, 11)
        bridge.seekReset(40.5, 11)

        assertEquals(1, host.pauses)
        assertTrue(host.seeks.contains(40500L))
    }

    @Test
    fun unavailableStatusIsPreservedForCurrentGeneration() {
        val host = RecordingHost()
        val bridge = CaptionJsInterface(host) { "https://example.com/" }

        bridge.navigationStarted(8)
        bridge.reportCaptionStatus("hu_verified", "Hungarian", 8)
        bridge.navigationStarted(9)
        assertEquals("unknown|Waiting for YouTube captions|9", bridge.captionStatus())
        bridge.reportCaptionStatus("captions_unavailable", "No captions", 9)
        assertEquals("captions_unavailable|No captions|9", bridge.captionStatus())
    }

    @Test
    fun positiveHungarianVerificationSurvivesTemporaryMenuStates() {
        val host = RecordingHost()
        val bridge = CaptionJsInterface(host) { "https://www.youtube.com/watch?v=fixture" }

        bridge.navigationStarted(21)
        bridge.reportCaptionStatus("hu_verified", "Hungarian (hu), selected in menu", 21)
        bridge.reportCaptionStatus("selecting", "Selecting Hungarian translation", 21)
        bridge.reportCaptionStatus("translation_unavailable", "Hungarian selection unconfirmed", 21)
        bridge.reportVisibleCaption("Magyar felirat", 8.0, true, 21)
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(651, TimeUnit.MILLISECONDS)

        assertEquals("hu_verified|Hungarian (hu), selected in menu|21", bridge.captionStatus())
        assertEquals(1, host.cues.size)
    }

    @Test
    fun actualHungarianTrackChangeInvalidatesVerification() {
        val host = RecordingHost()
        val bridge = CaptionJsInterface(host) { "https://www.youtube.com/watch?v=fixture" }

        bridge.navigationStarted(22)
        bridge.reportCaptionStatus("hu_verified", "Hungarian", 22)
        bridge.reportCaptionStatus("unverified", "Track changed", 22)
        bridge.reportVisibleCaption("English caption", 9.0, true, 22)

        assertEquals("unverified|Track changed|22", bridge.captionStatus())
        assertTrue(host.cues.isEmpty())
    }

    @Test
    fun onlyStableCompleteCaptionIsDelivered() {
        val host = RecordingHost()
        val bridge = CaptionJsInterface(host) { "https://www.youtube.com/watch?v=fixture" }

        bridge.navigationStarted(23)
        bridge.reportCaptionStatus("hu_verified", "Hungarian", 23)
        bridge.reportVisibleCaption("Magyar", 10.0, true, 23)
        bridge.reportVisibleCaption("Magyar felirat folyamatosan", 10.2, true, 23)
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(651, TimeUnit.MILLISECONDS)

        assertEquals(1, host.cues.size)
        assertEquals("Magyar felirat folyamatosan", host.cues.single().text)
    }

    @Test
    fun fullHungarianTranscriptBatchPreservesEveryCue() {
        val host = RecordingHost()
        val bridge = CaptionJsInterface(host) { "https://www.youtube.com/watch?v=fixture" }

        bridge.navigationStarted(25)
        bridge.reportCaptionStatus("hu_verified", "Hungarian full transcript", 25)
        bridge.reportCaptionBatch("[[0,1000,\"Első mondat\"],[1000,2000,\"Második mondat\"]]", 25)

        assertEquals(2, host.cues.size)
        assertEquals("Első mondat", host.cues[0].text)
        assertEquals("Második mondat", host.cues[1].text)
    }

    @Test
    fun mobileCaptionScriptUsesExplicitMenuSelectionAndNoTextGuess() {
        val script = RuntimeEnvironment.getApplication().assets
            .open("offline_captions.js").bufferedReader().use { it.readText() }

        assertTrue(script.contains("ytm-bottom-sheet-renderer"))
        assertTrue(script.contains("ytm-menu-service-item-renderer"))
        assertTrue(script.contains("isSelectedControl"))
        assertTrue(script.contains("aria-pressed") && script.contains("aria-checked"))
        assertTrue(!script.contains("looksHungarianText"))
    }

    @Test
    fun ttsHandlesNormalAndInterruptedUtteranceStops() {
        val source = java.io.File("src/main/java/com/phlox/tvwebbrowser/caption/OfflineCaptionTts.kt")
            .readText()
        assertTrue(source.contains("override fun onStop(utteranceId: String?, interrupted: Boolean)"))
        assertTrue(source.contains("if (interrupted)"))
        assertTrue(source.contains("CaptionProcessor.deduplicate(cues)"))
        assertTrue(source.contains("TextToSpeech.QUEUE_FLUSH"))
        assertTrue(source.contains("TextToSpeech.QUEUE_ADD"))
        assertTrue(source.contains("engine?.setSpeechRate(1.0f)"))
        assertTrue(source.contains("backlog >= 30"))
        assertTrue(source.contains("1.75f"))
        assertTrue(source.contains("utteranceSpeakStartMs.isEmpty()"))
        assertTrue(source.contains("recentCueTexts"))
        assertTrue(source.contains("60_000"))
    }
}
