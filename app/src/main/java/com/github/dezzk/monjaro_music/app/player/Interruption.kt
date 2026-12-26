package com.github.dezzk.monjaro_music.app.player

import android.media.AudioManager

/** What the player does when the audio focus moves. */
enum class FocusResponse { NONE, PAUSE, RESUME }

/**
 * Remembers that another app borrowed the sound while the music played: a phone call or a voice
 * assistant. Once it gives the sound back, the music goes on by itself, unless the driver has
 * paused it since or another app has taken the sound for good.
 */
class Interruption {

	var ongoing = false
		private set

	/** [playing]: whether the music sounds at the moment of the change. */
	fun onFocusChange(focusChange: Int, playing: Boolean): FocusResponse {
		if (focusChange == AudioManager.AUDIOFOCUS_GAIN) {
			val resume = ongoing
			end()
			return if (resume) FocusResponse.RESUME else FocusResponse.NONE
		}
		ongoing = focusChange != AudioManager.AUDIOFOCUS_LOSS && (playing || ongoing)
		return if (playing) FocusResponse.PAUSE else FocusResponse.NONE
	}

	/** The music has started or stopped for another reason, and the end of the call changes nothing. */
	fun end() {
		ongoing = false
	}
}
