package com.github.dezzk.monjaro_music.cards.player

import android.media.AudioManager
import android.widget.SeekBar
import com.github.dezzk.monjaro_music.cards.OnSeekBarChangeListener
import com.github.dezzk.monjaro_music.cards.databinding.VolumeRowBinding

/** The volume row of the player and radio cards: a slider over the media volume and its number. */
class VolumeControl(private val binding: VolumeRowBinding) {

	private val volume = StreamVolume(binding.root.context, AudioManager.STREAM_MUSIC)
	private var dragging = false

	fun initialize() {
		binding.volume.min = volume.min
		binding.volume.max = volume.max
		binding.volume.setOnSeekBarChangeListener(object : OnSeekBarChangeListener {
			override fun onStartTrackingTouch(p0: SeekBar?) {
				dragging = true
			}

			override fun onProgressChanged(p0: SeekBar?, p1: Int, p2: Boolean) {
				if (!p2) return
				volume.level = p1
				binding.volumeValue.text = p1.toString()
			}

			override fun onStopTrackingTouch(p0: SeekBar?) {
				dragging = false
			}
		})
		render(volume.level)
	}

	fun startPolling() = volume.follow(::render)

	fun stopPolling() = volume.stop()

	private fun render(level: Int) {
		if (dragging) return
		binding.volume.progress = level
		binding.volumeValue.text = level.toString()
	}
}
