package com.github.dezzk.monjaro_music.app.player

import kotlin.math.abs

/**
 * Where the system thinks the track is. Told a position and a speed once, it counts on by itself, so
 * it only needs telling again after a jump. Times are [android.os.SystemClock.elapsedRealtime].
 */
class ReportedPosition {
	private var position = 0L
	private var speed = 0F
	private var at = 0L

	fun report(position: Long, speed: Float, now: Long) {
		this.position = position
		this.speed = speed
		at = now
	}

	/** The track is not where the system has counted to. */
	fun isOff(position: Long, now: Long): Boolean {
		val counted = this.position + ((now - at) * speed).toLong()
		return abs(position - counted) > TOLERANCE_MILLIS
	}

	private companion object {
		// The sound starts a little later than asked, and the player's clock is not the system's.
		const val TOLERANCE_MILLIS = 1000L
	}
}
