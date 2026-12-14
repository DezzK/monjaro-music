package com.github.dezzk.monjaro_music.data

/**
 * Created by muhammad.mohsen on 11/3/2018.
 * just general constants
 */

object Const {
	const val MINIMALIST_SHARED_PREFERENCES = "Minimalist"

	/** "Previous" restarts the current chapter when it has played longer than this. */
	const val PREV_THRESHOLD = 5000L
}

/** The values the settings screen offers, and their defaults. */
object Settings {
	const val SPEED_MIN = 0.5F
	const val SPEED_MAX = 2F
	const val SPEED_STEP = 0.25F
	const val SPEED_DEFAULT = 1F

	val SEEK_JUMP_SECONDS = listOf(5, 10, 15, 30, 45, 60, 90, 120, 180, 300)
	const val SEEK_JUMP_DEFAULT = 60

	val SLEEP_TIMER_MINUTES = listOf(15, 30, 60)
}
