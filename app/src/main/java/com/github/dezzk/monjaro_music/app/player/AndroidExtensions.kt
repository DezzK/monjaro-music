package com.github.dezzk.monjaro_music.app.player

import android.content.BroadcastReceiver
import android.content.Context
import android.content.SharedPreferences
import android.util.Log

/**
 * Created by muhammad.mohsen on 11/4/2018.
 * General extension functions and properties
 */

fun Context.unregisterReceiverSafe(receiver: BroadcastReceiver) {
	try {
		unregisterReceiver(receiver)

	} catch (e: Exception) {
		e.message?.let { Log.e("unregisterReceiverSafe", it) }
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
