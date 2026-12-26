package com.github.dezzk.monjaro_music.cards

import java.util.Locale
import java.util.concurrent.TimeUnit

/** Every time on screen is written this way: "3:18" under an hour, "1:12:40" from an hour up. */
fun formatDuration(durationMillis: Long): String {
	val millis = durationMillis.coerceAtLeast(0L)
	val hours = TimeUnit.MILLISECONDS.toHours(millis)
	val minutes = TimeUnit.MILLISECONDS.toMinutes(millis) % 60
	val seconds = TimeUnit.MILLISECONDS.toSeconds(millis) % 60

	return if (hours > 0) String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
	else String.format(Locale.US, "%d:%02d", minutes, seconds)
}
