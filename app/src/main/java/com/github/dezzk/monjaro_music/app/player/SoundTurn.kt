package com.github.dezzk.monjaro_music.app.player

import android.content.SharedPreferences

/**
 * Whose turn it is to sound: the music's, the radio's or another app's. The music screens show the
 * music or the radio by it, all of them alike, and the steering wheel's media keys follow it too. The
 * turn goes to the one that starts to play or that the user opens on any screen. Saved, so it stays
 * through a restart in silence.
 *
 * The head unit's multimedia app hears the same key presses and answers them for the last of its own
 * sources that played, the radio included. Left alone, it and the player would both act on every
 * press and pull the sound back and forth.
 */
class SoundTurn(
	private val preferences: SharedPreferences,
	/** Tells the multimedia app to leave the keys alone until one of its sources plays again. */
	private val releaseFromHeadUnit: () -> Unit,
) {
	enum class Holder { MUSIC, RADIO, OTHER_APP }

	private var radioPlaying = false

	/** What the music screens show. Another app's turn leaves it as it was. */
	val radioShown: Boolean
		get() = preferences.getBoolean(SavedState.Key.RADIO_SHOWN, false)

	/** Who answers the media keys. */
	val holder: Holder
		get() = when {
			preferences.getBoolean(SavedState.Key.OTHER_APP_SOUNDS, false) -> Holder.OTHER_APP
			radioShown -> Holder.RADIO
			else -> Holder.MUSIC
		}

	fun toMusic() {
		give(radio = false)
		releaseFromHeadUnit()
	}

	fun toRadio() = give(radio = true)

	/**
	 * Something has taken the sound from the music for good. The radio does that as well, and its start
	 * may be reported before the loss.
	 */
	fun onSoundTaken() {
		if (!radioPlaying) preferences.put(SavedState.Key.OTHER_APP_SOUNDS, true)
	}

	/**
	 * The radio's state changed. Only a start gives it the turn: the radio goes on reporting that it
	 * plays for a while after the music has taken the sound from it.
	 */
	fun onRadioPlaying(playing: Boolean) {
		val started = playing && !radioPlaying
		radioPlaying = playing
		if (started) toRadio()
	}

	/** The other app is gone since the car was stopped: the keys go back to what the screens show. */
	fun onHeadUnitStarted() = give(radioShown)

	private fun give(radio: Boolean) {
		preferences.put(SavedState.Key.RADIO_SHOWN, radio)
		preferences.put(SavedState.Key.OTHER_APP_SOUNDS, false)
	}
}
