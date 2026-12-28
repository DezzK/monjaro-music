package com.github.dezzk.monjaro_music.app.player

/**
 * When another app last sounded. The head unit tells every app about a press of the steering wheel's
 * play/pause, and the app that has the media session answers it. While the player has not sounded
 * yet, nobody tells it that another one took the sound, so this is how it knows whose press that is.
 *
 * All times are of one clock, in milliseconds.
 */
class OtherSound {
	private var sounds = false
	private var endedAt: Long? = null

	/** Another app has started to sound or has stopped, at [now]. */
	fun onChange(sounds: Boolean, now: Long) {
		if (this.sounds && !sounds) endedAt = now
		this.sounds = sounds
	}

	/** The music or the radio plays: the other app's sound is history. */
	fun forget() {
		sounds = false
		endedAt = null
	}

	/** How long the other app has to answer a press before it counts as one for the player. */
	val answerMillis: Long
		get() = if (sounds || endedAt != null) KNOWN_PLAYER_MILLIS else ANSWER_MILLIS

	/** The press at [pressedAt] was the other app's: it sounds now, or the press has paused it. */
	fun answered(pressedAt: Long): Boolean = sounds || endedAt.let { it != null && it > pressedAt - PAUSED_BEFORE_MILLIS }

	private companion object {
		// The player's session and the multimedia app start their source well within this.
		const val ANSWER_MILLIS = 500L
		// A streaming app loads the track before it goes on.
		const val KNOWN_PLAYER_MILLIS = 2_000L
		// The other app may hear of the press first and be silent by the time it gets here.
		const val PAUSED_BEFORE_MILLIS = 1_000L
	}
}
