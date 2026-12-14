package com.github.dezzk.monjaro_music.app.radio

import android.view.View
import com.github.dezzk.monjaro_music.app.player.showPlayState
import com.github.dezzk.monjaro_music.databinding.RadioMiniPlayerBinding
import com.github.dezzk.monjaro_music.radio.Radio
import com.github.dezzk.monjaro_music.radio.RadioState

/**
 * The bar under the station list in the narrow part of a split, where the radio card is hidden
 * while the list shows: the station, play/pause and the next station. A tap on the station calls
 * [onOpen] to bring the card back.
 */
class RadioMiniPlayer(
	private val binding: RadioMiniPlayerBinding,
	private val onOpen: () -> Unit,
) {
	private val context = binding.root.context

	fun initialize() {
		binding.root.visibility = View.VISIBLE
		binding.miniOpen.setOnClickListener { onOpen() }
		binding.miniPlayPause.setOnClickListener { Radio.togglePlay() }
		binding.miniNext.setOnClickListener { Radio.seek(up = true) }
	}

	fun render(state: RadioState) {
		val headline = RadioHeadline.of(state, context)
		binding.miniBand.text = state.band.name
		binding.miniFrequency.text = headline.frequency
		binding.miniTitle.text = headline.title
		binding.miniSubtitle.text = headline.text
		binding.miniSubtitle.visibility = if (headline.text.isEmpty()) View.GONE else View.VISIBLE
		binding.miniPlayPause.showPlayState(state.playing)
	}
}
