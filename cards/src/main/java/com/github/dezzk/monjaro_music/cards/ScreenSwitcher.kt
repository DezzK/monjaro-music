package com.github.dezzk.monjaro_music.cards

import android.view.View
import com.github.dezzk.monjaro_music.api.Player
import com.github.dezzk.monjaro_music.api.PlayerState
import com.github.dezzk.monjaro_music.api.RadioTuner

/**
 * Which screen the window shows: the music (the player and the library) or the radio. The player says
 * which, one for all the windows there are, see [PlayerState.radioShown].
 */
class ScreenSwitcher(
	private val music: View,
	private val radio: View,
	private val player: Player,
	/** Null when this head unit has no radio: the music screen only. */
	private val tuner: RadioTuner?,
	private val onSwitched: () -> Unit,
) : Player.Listener {
	var radioShown = false
		private set

	fun initialize() {
		show(player.state.radioShown)
		player.addListener(this)
	}

	fun release() = player.removeListener(this)

	override fun onPlayerChanged(state: PlayerState) {
		if (state.radioShown == radioShown) return
		show(state.radioShown)
		onSwitched()
	}

	private fun show(radio: Boolean) {
		radioShown = radio
		music.visibility = if (radio) View.GONE else View.VISIBLE
		this.radio.visibility = if (radio) View.VISIBLE else View.GONE
		if (radio) tuner?.connect()
	}
}
