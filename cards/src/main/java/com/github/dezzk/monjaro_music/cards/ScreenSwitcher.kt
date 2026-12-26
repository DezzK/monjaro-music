package com.github.dezzk.monjaro_music.cards

import android.view.View
import com.github.dezzk.monjaro_music.api.Player
import com.github.dezzk.monjaro_music.api.RadioTuner

/**
 * Which screen the window shows: the music (the player and the library) or the radio. The sound
 * follows the screen. Opening the radio turns it on, and the head unit's audio focus pauses the
 * music; what happens on the way back is up to the player, see [Player.returnFromRadio].
 */
class ScreenSwitcher(
	private val music: View,
	private val radio: View,
	private val player: Player,
	/** Null when this head unit has no radio: the music screen only. */
	private val tuner: RadioTuner?,
	private val memory: ScreenMemory,
) {
	val radioShown: Boolean get() = radio.visibility == View.VISIBLE

	fun initialize() = show(radio = tuner != null && memory.radioShown)

	fun showRadio() {
		if (tuner == null) return
		show(radio = true)
		tuner.play()
	}

	fun showMusic() {
		show(radio = false)
		player.returnFromRadio()
	}

	private fun show(radio: Boolean) {
		memory.radioShown = radio
		music.visibility = if (radio) View.GONE else View.VISIBLE
		this.radio.visibility = if (radio) View.VISIBLE else View.GONE
		if (radio) tuner?.connect()
	}
}
