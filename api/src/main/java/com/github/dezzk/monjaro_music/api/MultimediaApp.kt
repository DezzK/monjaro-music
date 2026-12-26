package com.github.dezzk.monjaro_music.api

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * The head unit's own multimedia app: the radio, USB and Bluetooth music. Monjaro Music runs the
 * radio through it and shares the steering wheel's media keys with it.
 */
object MultimediaApp {
	const val PACKAGE = "com.ecarx.multimedia"

	/** The service that runs the radio for other apps. */
	val radioService = ComponentName(PACKAGE, "com.tethys.radio.service.RadioAppService")

	/** This head unit has a radio to run. */
	fun hasRadio(context: Context): Boolean =
		context.packageManager.resolveService(Intent().setComponent(radioService), 0) != null

	/** Opens the head unit's own radio screen on [band]. */
	fun openRadio(context: Context, band: RadioBand) {
		val intent = Intent().apply {
			component = ComponentName(PACKAGE, LAUNCHER_ACTIVITY)
			addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
			putExtra(EXTRA_START_APP, if (band == RadioBand.AM) START_AM else START_FM)
		}
		try {
			context.startActivity(intent)
		} catch (e: ActivityNotFoundException) {
			Log.w(TAG, "No radio screen to open", e)
		}
	}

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

	private const val TAG = "MultimediaApp"

	private const val LAUNCHER_ACTIVITY = "com.tethys.media.WelcomeActivity"
	// The app's launcher picks its screen by this extra; the key is spelled as it spells it.
	private const val EXTRA_START_APP = "START_APP_KAY"
	private const val START_FM = "radio_fm"
	private const val START_AM = "radio_am"

	private const val ACTION_SET_KEY_MODE = "com.tethys.key.manager.SET_KEY_MODE_ACTION"
	private const val EXTRA_KEY_MODE = "keyMode"
	private const val KEY_MODE_NONE = -1
}
