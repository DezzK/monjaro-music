package com.github.dezzk.monjaro_music.cards.player

import android.content.Context
import android.media.AudioManager
import android.widget.SeekBar
import com.github.dezzk.monjaro_music.cards.OnSeekBarChangeListener
import com.github.dezzk.monjaro_music.cards.databinding.VolumeRowBinding
import com.github.dezzk.monjaro_music.files.Moirai

/**
 * The volume row of the player and radio cards: a slider over the media volume and its number.
 * The volume can change from the steering wheel or the system bar, so while the card is visible
 * the row follows it.
 */
class VolumeControl(private val binding: VolumeRowBinding) {

	private val audioManager = binding.root.context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
	private var dragging = false

	private val poll = object : Runnable {
		override fun run() {
			render()
			Moirai.MAIN.postDelayed(this, POLL_MILLIS)
		}
	}

	fun initialize() {
		binding.volume.min = audioManager.getStreamMinVolume(STREAM)
		binding.volume.max = audioManager.getStreamMaxVolume(STREAM)
		binding.volume.setOnSeekBarChangeListener(object : OnSeekBarChangeListener {
			override fun onStartTrackingTouch(p0: SeekBar?) {
				dragging = true
			}

			override fun onProgressChanged(p0: SeekBar?, p1: Int, p2: Boolean) {
				if (!p2) return
				audioManager.setStreamVolume(STREAM, p1, 0)
				binding.volumeValue.text = p1.toString()
			}

			override fun onStopTrackingTouch(p0: SeekBar?) {
				dragging = false
			}
		})
		render()
	}

	fun startPolling() {
		Moirai.MAIN.removeCallbacks(poll)
		Moirai.MAIN.post(poll)
	}

	fun stopPolling() {
		Moirai.MAIN.removeCallbacks(poll)
	}

	private fun render() {
		if (dragging) return
		val volume = audioManager.getStreamVolume(STREAM)
		binding.volume.progress = volume
		binding.volumeValue.text = volume.toString()
	}

	private companion object {
		const val STREAM = AudioManager.STREAM_MUSIC
		const val POLL_MILLIS = 500L
	}
}
