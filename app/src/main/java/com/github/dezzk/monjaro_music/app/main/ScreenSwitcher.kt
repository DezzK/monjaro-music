package com.github.dezzk.monjaro_music.app.main

import android.view.View
import com.github.dezzk.monjaro_music.core.evt.EventBus
import com.github.dezzk.monjaro_music.data.EventSource
import com.github.dezzk.monjaro_music.data.EventType
import com.github.dezzk.monjaro_music.data.MediaKeys
import com.github.dezzk.monjaro_music.data.State
import com.github.dezzk.monjaro_music.data.SystemEvent
import com.github.dezzk.monjaro_music.radio.Radio

/**
 * Which screen the window shows: the music (the player and the library) or the radio. The sound
 * follows the screen. Opening the radio turns it on, and the head unit's audio focus pauses the
 * music; leaving a playing radio pauses it and plays the music, if there is a track. The steering
 * wheel's keys follow it too: back on the music they are the player's, see [MediaKeys].
 */
class ScreenSwitcher(
	private val music: View,
	private val radio: View,
	/** No radio service on this head unit: the music screen only. */
	private val radioAvailable: Boolean,
) {
	val radioShown: Boolean get() = radio.visibility == View.VISIBLE

	fun initialize() = show(radio = radioAvailable && State.radioShown)

	fun showRadio() {
		if (!radioAvailable) return
		show(radio = true)
		Radio.play()
	}

	fun showMusic() {
		val radioWasPlaying = Radio.state.playing
		show(radio = false)
		State.mediaKeys.claim()
		if (!radioWasPlaying) return
		Radio.pause()
		if (State.Track.isSet) EventBus.send(SystemEvent(EventSource.FRAGMENT, EventType.PLAY))
	}

	private fun show(radio: Boolean) {
		State.radioShown = radio
		music.visibility = if (radio) View.GONE else View.VISIBLE
		this.radio.visibility = if (radio) View.VISIBLE else View.GONE
		if (radio) Radio.connect(this.radio.context)
	}
}
