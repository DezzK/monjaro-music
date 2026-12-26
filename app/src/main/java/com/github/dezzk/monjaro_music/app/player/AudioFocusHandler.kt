package com.github.dezzk.monjaro_music.app.player

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager

/**
 * Created by muhammad.mohsen on 4/7/2019.
 * Handles audio focus requests, it is fucking infuriating!!
 * Thanks #google
 * https://developer.android.com/guide/topics/media-apps/audio-focus
 *
 * The system gives the focus back after a phone call only to an app that has not abandoned it. So
 * [abandon] is for a pause the music should not come back from by itself.
 */

class AudioFocusHandler(private val audioFocusChangeListener: AudioManager.OnAudioFocusChangeListener, context: Context) {

	private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
	private val focusRequest = createFocusRequest(audioFocusChangeListener)
	private val interruption = Interruption()

	/** Another app has borrowed the sound, and the music goes on when it gives it back. */
	val interrupted: Boolean
		get() = interruption.ongoing

	/** Requests the audio focus. False when the system refuses, as it may during a phone call. */
	fun request(): Boolean {
		val focusRequest = createFocusRequest(audioFocusChangeListener)
		val granted = audioManager.requestAudioFocus(focusRequest!!) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
		if (granted) interruption.end()
		return granted
	}

	// abandon audio focus
	fun abandon() {
		interruption.end()
		audioManager.abandonAudioFocusRequest(focusRequest!!)
	}

	fun responseTo(focusChange: Int, playing: Boolean): FocusResponse = interruption.onFocusChange(focusChange, playing)

	// creates a "FocusRequest" for Oreo and above
	private fun createFocusRequest(audioFocusChangeListener: AudioManager.OnAudioFocusChangeListener): AudioFocusRequest? {
		return AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).run {

			setAudioAttributes(AudioAttributes.Builder().run {
				setUsage(AudioAttributes.USAGE_MEDIA)
				setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
				build()
			})

			setOnAudioFocusChangeListener(audioFocusChangeListener)
			setAcceptsDelayedFocusGain(false)
			build()
		}
	}
}
