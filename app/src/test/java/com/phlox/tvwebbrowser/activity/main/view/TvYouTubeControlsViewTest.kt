package com.phlox.tvwebbrowser.activity.main.view

import androidx.appcompat.app.AppCompatActivity
import com.phlox.tvwebbrowser.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TvYouTubeControlsViewTest {
    private lateinit var activity: AppCompatActivity
    private lateinit var view: TvYouTubeControlsView

    @Before
    fun setUp() {
        activity = Robolectric.buildActivity(AppCompatActivity::class.java).setup().get()
        activity.setTheme(R.style.AppTheme)
        view = TvYouTubeControlsView(activity)
        view.callback = object : TvYouTubeControlsView.Callback {
            override fun openYouTube() = Unit
            override fun openYouTubeSearch() = Unit
            override fun togglePlayback() = Unit
            override fun toggleFullscreen() = Unit
            override fun refresh() = Unit
            override fun dubbingEnabled() = false
            override fun setDubbingEnabled(enabled: Boolean) = Unit
            override fun dubbingStatus() = "Dubbing: Off"
            override fun setAnnaVoice() = Unit
            override fun originalVolume(delta: Int) = Unit
            override fun originalVolume() = 50
            override fun setDubbingVolume(delta: Int) = Unit
            override fun dubbingVolume() = 50
        }
        view.renderStatus()
        view.renderVolumes()
    }

    @Test
    fun `D-pad focus chain stays in the YouTube controls`() {
        val youTube = view.findViewById<android.view.View>(R.id.btnYouTube)
        val search = view.findViewById<android.view.View>(R.id.btnSearch)
        val play = view.findViewById<android.view.View>(R.id.btnPlayPause)
        val full = view.findViewById<android.view.View>(R.id.btnFullscreen)
        val refresh = view.findViewById<android.view.View>(R.id.btnRefresh)

        assertTrue(youTube.isFocusable)
        assertTrue(search.isFocusable)
        assertTrue(play.isFocusable)
        assertTrue(full.isFocusable)
        assertTrue(refresh.isFocusable)
        assertEquals(R.id.btnSearch, youTube.nextFocusRightId)
        assertEquals(R.id.btnPlayPause, search.nextFocusRightId)
        assertEquals(R.id.btnFullscreen, play.nextFocusRightId)
        assertEquals(R.id.btnRefresh, full.nextFocusRightId)
    }

    @Test
    fun `unsupported Imre voice stays disabled and Anna stays supported`() {
        val anna = view.findViewById<android.view.View>(R.id.btnVoiceAnna)
        val imre = view.findViewById<android.view.View>(R.id.btnVoiceImre)
        assertTrue(anna.isFocusable)
        assertTrue(anna.isEnabled)
        assertFalse(imre.isFocusable)
        assertFalse(imre.isClickable)
        assertFalse(imre.isEnabled)
    }

    @Test
    fun `volume and dubbing controls expose current values`() {
        assertEquals("Original: 50%", view.findViewById<android.widget.TextView>(R.id.btnOriginalPlus).text)
        assertEquals("Dub: 50%", view.findViewById<android.widget.TextView>(R.id.btnDubPlus).text)
        assertEquals("Dubbing: Off", view.findViewById<android.widget.TextView>(R.id.tvDubStatus).text)
    }
}
