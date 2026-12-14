package com.github.dezzk.monjaro_music.core.ext

import android.content.BroadcastReceiver
import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import java.util.Locale
import java.util.Timer
import java.util.concurrent.TimeUnit


/**
 * Created by muhammad.mohsen on 11/4/2018.
 * General extension functions and properties
 */

val String.Companion.EMPTY
	get() = ""

fun Context.unregisterReceiverSafe(receiver: BroadcastReceiver) {
	try {
		unregisterReceiver(receiver)

	} catch (e: Exception) {
		e.message?.let { Log.e("unregisterReceiverSafe", it) }
	}
}

fun Timer?.cancelSafe() {
	try {
		this?.cancel()

	} catch (e: Exception) {
		e.message?.let { Log.e("cancelSafe", it) }
	}
}

fun SharedPreferences.put(key: String, value: Any) {
	val editor = this.edit()

	when (value) {
		is String -> editor.putString(key, value)
		is Int -> editor.putInt(key, value)
		is Long -> editor.putLong(key, value)
		is Float -> editor.putFloat(key, value)
		is Boolean -> editor.putBoolean(key, value)
	}

	editor.apply()
}

/** Every time on screen is written this way: "3:18" under an hour, "1:12:40" from an hour up. */
fun formatDuration(durationMillis: Long): String {
	val millis = durationMillis.coerceAtLeast(0L)
	val hours = TimeUnit.MILLISECONDS.toHours(millis)
	val minutes = TimeUnit.MILLISECONDS.toMinutes(millis) % 60
	val seconds = TimeUnit.MILLISECONDS.toSeconds(millis) % 60

	return if (hours > 0) String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
	else String.format(Locale.US, "%d:%02d", minutes, seconds)
}
