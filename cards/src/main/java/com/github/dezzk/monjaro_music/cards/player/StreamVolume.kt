package com.github.dezzk.monjaro_music.cards.player

import android.content.Context
import android.media.AudioManager
import android.util.Log
import com.github.dezzk.monjaro_music.files.Moirai

/**
 * The volume of one audio stream. It can change from the steering wheel or the system bar and the
 * system does not say so, so while somebody follows it, it is read again and again.
 */
class StreamVolume(context: Context, private val stream: Int) {

	private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
	private var poll: Runnable? = null

	val min: Int get() = audioManager.getStreamMinVolume(stream)
	val max: Int get() = audioManager.getStreamMaxVolume(stream)

	var level: Int
		get() = audioManager.getStreamVolume(stream)
		set(value) {
			try {
				audioManager.setStreamVolume(stream, value, 0)
			} catch (e: SecurityException) {
				Log.w(TAG, "Stream $stream does not let this app change its volume", e)
			}
		}

	/** One press of a louder or quieter button: about a twentieth of the range. */
	fun step(louder: Boolean) {
		val step = ((max - min) / STEPS).coerceAtLeast(1)
		level = (level + if (louder) step else -step).coerceIn(min, max)
	}

	/** Tells the level now and then regularly, until [stop]. */
	fun follow(onLevel: (Int) -> Unit) {
		stop()
		poll = object : Runnable {
			override fun run() {
				onLevel(level)
				Moirai.MAIN.postDelayed(this, POLL_MILLIS)
			}
		}.also { Moirai.MAIN.post(it) }
	}

	fun stop() {
		poll?.let(Moirai.MAIN::removeCallbacks)
		poll = null
	}

	private companion object {
		const val TAG = "StreamVolume"
		const val POLL_MILLIS = 500L
		const val STEPS = 20
	}
}
