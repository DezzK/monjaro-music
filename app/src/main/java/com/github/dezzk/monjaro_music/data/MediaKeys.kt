package com.github.dezzk.monjaro_music.data

import android.content.SharedPreferences
import com.github.dezzk.monjaro_music.core.ext.put

/**
 * Whether the player answers the steering wheel's media keys now. The head unit's multimedia app
 * hears the same presses and answers them for the last of its own sources that played, the radio
 * included. Left alone, both would act on every press and pull the sound back and forth. So they
 * take turns, and the keys go with the sound: the player claims them when it starts playing, or
 * when the music screen comes back in place of the radio, and hands them over when another app
 * takes the sound for good or the radio starts. Saved, so a restarted player does not grab them.
 */
class MediaKeys(
	private val preferences: SharedPreferences,
	/** Tells the multimedia app to leave the keys alone until one of its sources plays again. */
	private val releaseFromHeadUnit: () -> Unit,
) {
	private var radioPlaying = false

	val ours: Boolean
		get() = preferences.getBoolean(State.Key.MEDIA_KEYS_OURS, true)

	fun claim() {
		preferences.put(State.Key.MEDIA_KEYS_OURS, true)
		releaseFromHeadUnit()
	}

	fun handOver() {
		preferences.put(State.Key.MEDIA_KEYS_OURS, false)
	}

	/**
	 * The radio's state changed. Only its start hands the keys over: the radio reports a playing
	 * station many times over, and a report that comes after the player has claimed the keys,
	 * before the radio hears it lost the sound, must not take them back.
	 */
	fun onRadioPlaying(playing: Boolean) {
		if (playing && !radioPlaying) handOver()
		radioPlaying = playing
	}
}
