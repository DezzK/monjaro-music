package com.github.dezzk.monjaro_music.app.player

import android.content.SharedPreferences

/**
 * What the music screens show: the music or the radio. The choice is one for all of them, the driver's
 * and the passenger's, so it lives with the player. The user makes it with the buttons of any screen,
 * and it also goes with the sound: the one that starts to play is shown, whatever started it. Saved, so
 * it stays through a restart in silence.
 */
class ShownSource(private val preferences: SharedPreferences) {
	private val music = PlayingReports()
	private val tuner = PlayingReports()

	val radio: Boolean
		get() = preferences.getBoolean(SavedState.Key.RADIO_SHOWN, false)

	fun showRadio() = preferences.put(SavedState.Key.RADIO_SHOWN, true)

	fun showMusic() = preferences.put(SavedState.Key.RADIO_SHOWN, false)

	fun onMusicPlaying(playing: Boolean) {
		if (music.isStart(playing)) showMusic()
	}

	fun onRadioPlaying(playing: Boolean) {
		if (tuner.isStart(playing)) showRadio()
	}
}
