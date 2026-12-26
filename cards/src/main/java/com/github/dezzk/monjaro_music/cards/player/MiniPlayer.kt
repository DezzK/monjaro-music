package com.github.dezzk.monjaro_music.cards.player

import android.view.View
import com.github.dezzk.monjaro_music.api.Player
import com.github.dezzk.monjaro_music.api.PlayerState
import com.github.dezzk.monjaro_music.api.togglePlay
import com.github.dezzk.monjaro_music.cards.R
import com.github.dezzk.monjaro_music.cards.TrackLabels
import com.github.dezzk.monjaro_music.cards.databinding.MiniPlayerBinding
import com.github.dezzk.monjaro_music.cards.formatDuration

/**
 * The bar under the library in the narrow part of a split, where the player card is hidden while
 * the library shows: what plays, how far along it is, play/pause and next. A tap on the track
 * calls [onOpen] to bring the player back.
 */
class MiniPlayer(
	private val binding: MiniPlayerBinding,
	private val player: Player,
	private val onOpen: () -> Unit,
) : Player.Listener {

	private val context = binding.root.context

	fun initialize() {
		binding.root.visibility = View.VISIBLE
		// The bar's rounded outline trims the cover's ripple and the progress line's ends.
		binding.root.clipToOutline = true
		binding.miniCover.clipToOutline = true

		binding.miniOpen.setOnClickListener { onOpen() }
		binding.miniPlayPause.setOnClickListener { player.togglePlay() }
		binding.miniNext.setOnClickListener { player.next() }
		player.addListener(this)
	}

	fun release() {
		player.removeListener(this)
	}

	override fun onPlayerChanged(state: PlayerState) {
		val track = state.track
		binding.miniTitle.text = if (track.isSet) track.title else context.getString(R.string.nothingPlaying)
		binding.miniSubtitle.text = if (track.isSet) TrackLabels.joined(listOf(
			track.artist,
			context.getString(R.string.trackProgress, formatDuration(state.position), formatDuration(track.duration)),
		)) else ""
		binding.miniProgress.max = track.duration.toInt()
		binding.miniProgress.progress = state.position.toInt()
		binding.miniPlayPause.showPlayState(state.playing)
		// The state changes every second with the position; the cover only needs loading for a new track.
		if (binding.miniCover.tag != track.path) binding.miniCover.showCoverOf(track.path)
	}
}
