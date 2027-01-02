package com.phlox.tvwebbrowser.activity.main.view

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import androidx.core.view.isVisible
import com.phlox.tvwebbrowser.R
import com.phlox.tvwebbrowser.databinding.ViewTvYoutubeControlsBinding

class TvYouTubeControlsView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : LinearLayout(context, attrs) {
    interface Callback {
        fun openYouTube()
        fun openYouTubeSearch()
        fun togglePlayback()
        fun toggleFullscreen()
        fun refresh()
        fun dubbingEnabled(): Boolean
        fun setDubbingEnabled(enabled: Boolean)
        fun dubbingStatus(): String
        fun setAnnaVoice()
        fun originalVolume(delta: Int)
        fun originalVolume(): Int
        fun setDubbingVolume(delta: Int)
        fun dubbingVolume(): Int
    }

    var callback: Callback? = null

    private val vb = ViewTvYoutubeControlsBinding.inflate(LayoutInflater.from(context), this)
    private val handler = Handler(Looper.getMainLooper())
    private val statusRefresh = object : Runnable {
        override fun run() {
            renderStatus()
            renderVolumes()
            handler.postDelayed(this, 1000)
        }
    }

    init {
        orientation = VERTICAL
        setPadding(
            resources.getDimensionPixelSize(R.dimen.ds_space_gutter),
            resources.getDimensionPixelSize(R.dimen.ds_space_gutter),
            resources.getDimensionPixelSize(R.dimen.ds_space_gutter),
            resources.getDimensionPixelSize(R.dimen.ds_space_gutter),
        )
        setBackgroundResource(R.drawable.ds_menu_bg)

        vb.btnYouTube.setOnClickListener { dismissBar(); callback?.openYouTube() }
        vb.btnSearch.setOnClickListener { dismissBar(); callback?.openYouTubeSearch() }
        vb.btnPlayPause.setOnClickListener { dismissBar(); callback?.togglePlayback() }
        vb.btnFullscreen.setOnClickListener { dismissBar(); callback?.toggleFullscreen() }
        vb.btnRefresh.setOnClickListener { dismissBar(); callback?.refresh() }
        vb.btnDub.setOnClickListener {
            val enabled = callback?.dubbingEnabled() == false
            callback?.setDubbingEnabled(enabled)
            renderStatus()
        }
        vb.btnVoiceAnna.setOnClickListener { callback?.setAnnaVoice() }
        vb.btnOriginalMinus.setOnClickListener { callback?.originalVolume(-5); renderVolumes() }
        vb.btnOriginalPlus.setOnClickListener { callback?.originalVolume(5); renderVolumes() }
        vb.btnDubMinus.setOnClickListener { callback?.setDubbingVolume(-5); renderVolumes() }
        vb.btnDubPlus.setOnClickListener { callback?.setDubbingVolume(5); renderVolumes() }
        vb.btnAudio.setOnClickListener {
            if (!closeAudio()) {
                vb.audioPanel.isVisible = true
                focusButton(vb.btnDub)
            }
        }
        vb.btnVoiceImre.isEnabled = false
        vb.btnVoiceImre.isFocusable = false
        vb.btnVoiceImre.isClickable = false
        renderStatus()
        renderVolumes()
    }

    var dismissBar: () -> Unit = {}
    private val primary by lazy {
        listOf(vb.btnYouTube, vb.btnSearch, vb.btnPlayPause, vb.btnFullscreen, vb.btnRefresh, vb.btnAudio)
    }
    private val audio by lazy {
        listOf(vb.btnDub, vb.btnVoiceAnna, vb.btnOriginalMinus, vb.btnOriginalPlus, vb.btnDubMinus, vb.btnDubPlus)
    }
    private var selected: View = vb.btnPlayPause

    private fun focusButton(button: View) {
        selected = button
        button.requestFocus()
    }

    fun openBar() {
        isVisible = true
        vb.audioPanel.isVisible = false
        renderStatus()
        renderVolumes()
        focusButton(vb.btnPlayPause)
        post { if (isVisible && !hasFocus()) selected.requestFocus() }
    }

    fun closeAudio(): Boolean {
        if (!vb.audioPanel.isVisible) return false
        vb.audioPanel.isVisible = false
        focusButton(vb.btnAudio)
        return true
    }

    fun handleRemote(event: KeyEvent): Boolean {
        val row: List<View> = if (vb.audioPanel.isVisible) audio else primary
        val target = findFocus()?.takeIf { it in row } ?: selected
        val index = row.indexOf(target).coerceAtLeast(0)
        val release = event.action == KeyEvent.ACTION_UP && !event.isCanceled
        when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> {
                val step = if (event.keyCode == KeyEvent.KEYCODE_DPAD_LEFT) -1 else 1
                if (event.action == KeyEvent.ACTION_DOWN) focusButton(row[(index + step).coerceIn(row.indices)])
            }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_BUTTON_A -> if (release) target.performClick()
            KeyEvent.KEYCODE_DPAD_UP -> if (release) closeAudio()
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_MENU -> if (release) dismissBar()
            else -> return false
        }
        return true
    }

    fun renderStatus() {
        val enabled = callback?.dubbingEnabled() == true
        vb.btnDub.setText(
            if (enabled) R.string.youtube_auto_dub_on else R.string.youtube_auto_dub_off,
        )
        vb.tvDubStatus.text = callback?.dubbingStatus()
            ?: context.getString(R.string.youtube_dubbing_status)
    }

    fun renderVolumes() {
        val original = callback?.originalVolume() ?: 0
        val dubbing = callback?.dubbingVolume() ?: 0
        vb.btnOriginalPlus.text = context.getString(R.string.youtube_original_volume, original)
        vb.btnDubPlus.text = context.getString(R.string.youtube_dub_volume, dubbing)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        handler.removeCallbacks(statusRefresh)
        handler.post(statusRefresh)
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacks(statusRefresh)
        super.onDetachedFromWindow()
    }
}
