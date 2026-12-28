package com.github.dezzk.monjaro_music.app

import android.os.SystemClock

/**
 * Tells a process that came up with the head unit from one that was restarted during a drive. After
 * the car was stopped neither the music nor the radio goes on by itself, so a process that came up
 * with the head unit takes nothing saved as playing for something that plays.
 */
object HeadUnit {
	// The launcher brings the app up within the first minute, and a cold head unit is slower.
	private const val START_MILLIS = 120_000L

	fun justStarted(uptimeMillis: Long = SystemClock.elapsedRealtime()): Boolean = uptimeMillis < START_MILLIS
}
