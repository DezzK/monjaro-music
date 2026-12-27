package com.github.dezzk.monjaro_music.api

/** What the player is doing at one moment. Parts that did not change keep their instance. */
data class PlayerState(
	val track: Track = Track(),
	val playing: Boolean = false,
	/** Milliseconds from the start of the track. */
	val position: Long = 0L,
	val queue: PlayQueueState = PlayQueueState(),
	val speed: Float = PlayerSettings.SPEED_DEFAULT,
	/** What [Player.skipForward] and [Player.skipBack] jump by. */
	val skipSeconds: Int = PlayerSettings.SKIP_SECONDS_DEFAULT,
	/** Null while the timer is off. */
	val sleepTimer: SleepTimerState? = null,
	/** Every music screen shows the radio in place of the music. It changes by [Player.openRadio], [Player.returnFromRadio] and with the sound. */
	val radioShown: Boolean = false,
)

data class Track(
	val path: String = "",
	val title: String = "",
	val artist: String = "",
	val album: String = "",
	val duration: Long = 0L,
	val chapters: List<Chapter> = emptyList(),
) {
	/** There is a track to show. With a path but no title its drive is not mounted, or the file is gone. */
	val isSet: Boolean get() = title.isNotEmpty()

	val hasChapters: Boolean get() = chapters.size > 1
}

/** The queue as it stands: its tracks in order, where it is and what comes next. */
data class PlayQueueState(
	val tracks: List<String> = emptyList(),
	/**
	 * The position of the current track. When the current track was taken out of the queue it is
	 * the position before the one that plays next, -1 at the start.
	 */
	val index: Int = 0,
	val shuffle: Boolean = false,
	val repeat: RepeatMode = RepeatMode.OFF,
	/** What plays once the current track ends; null when it can't say (shuffle) or nothing follows. */
	val next: String? = null,
)

/** In the order the repeat button goes through them. */
enum class RepeatMode { OFF, ALL, ONE }

data class SleepTimerState(
	/** What it was started with. */
	val minutes: Int,
	val millisLeft: Long,
)

/** The values the settings screen offers, and their defaults. */
object PlayerSettings {
	const val SPEED_MIN = 0.5F
	const val SPEED_MAX = 2F
	const val SPEED_STEP = 0.25F
	const val SPEED_DEFAULT = 1F

	val SKIP_SECONDS = listOf(5, 10, 15, 30, 45, 60, 90, 120, 180, 300)
	const val SKIP_SECONDS_DEFAULT = 60

	val SLEEP_TIMER_MINUTES = listOf(15, 30, 60)
}
