package com.github.dezzk.monjaro_music.radio

import android.content.Context
import android.content.Intent

/**
 * The head unit's own multimedia app: the radio, USB and Bluetooth music. Monjaro Music runs the
 * radio through it ([Radio]) and shares the steering wheel's media keys with it.
 */
object MultimediaApp {
	const val PACKAGE = "com.ecarx.multimedia"

	/**
	 * Tells the app to leave the steering wheel's media keys alone until one of its own sources
	 * takes the sound again. It hears every key press and answers it for the last of its sources
	 * that played, even after another app has taken the sound, so without this a radio played once
	 * would answer the keys along with the player. Its own screens set the same key mode with this
	 * broadcast, and its receiver takes it from any app.
	 */
	fun releaseMediaKeys(context: Context) {
		val intent = Intent(ACTION_SET_KEY_MODE)
			.setPackage(PACKAGE)
			.putExtra(EXTRA_KEY_MODE, KEY_MODE_NONE)
		context.sendBroadcast(intent)
	}

	private const val ACTION_SET_KEY_MODE = "com.tethys.key.manager.SET_KEY_MODE_ACTION"
	private const val EXTRA_KEY_MODE = "keyMode"
	private const val KEY_MODE_NONE = -1
}
