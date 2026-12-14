package com.github.dezzk.monjaro_music.app.player

import android.view.View
import com.github.dezzk.monjaro_music.R
import com.github.dezzk.monjaro_music.app.TrackLabels
import com.github.dezzk.monjaro_music.core.Moirai
import com.github.dezzk.monjaro_music.core.evt.EventBus
import com.github.dezzk.monjaro_music.core.ext.formatDuration
import com.github.dezzk.monjaro_music.data.EventSource
import com.github.dezzk.monjaro_music.data.EventType
import com.github.dezzk.monjaro_music.data.State
import com.github.dezzk.monjaro_music.data.SystemEvent
import com.github.dezzk.monjaro_music.databinding.MiniPlayerBinding

/**
 * The bar under the library in the narrow part of a split, where the player card is hidden while
 * the library shows: what plays, how far along it is, play/pause and next. A tap on the track
 * calls [onOpen] to bring the player back.
 */
class MiniPlayer(
	private val binding: MiniPlayerBinding,
	private val onOpen: () -> Unit,
) : EventBus.Subscriber {

	private val context = binding.root.context

	fun initialize() {
		EventBus.subscribe(this)
		binding.root.visibility = View.VISIBLE
		// The bar's rounded outline trims the cover's ripple and the progress line's ends.
		binding.root.clipToOutline = true
		binding.miniCover.clipToOutline = true

		binding.miniOpen.setOnClickListener { onOpen() }
		binding.miniPlayPause.setOnClickListener {
			EventBus.send(SystemEvent(EVENT_SOURCE, if (State.isPlaying) EventType.PAUSE else EventType.PLAY))
			render()
		}
		binding.miniNext.setOnClickListener {
			EventBus.send(SystemEvent(EVENT_SOURCE, EventType.PLAY_NEXT))
			render()
		}
		render()
	}

	fun release() {
		EventBus.unsubscribe(this)
	}

	private fun render() {
		val hasTrack = State.Track.isSet
		binding.miniTitle.text = if (hasTrack) State.Track.title else context.getString(R.string.nothingPlaying)
		binding.miniSubtitle.text = if (hasTrack) TrackLabels.joined(listOf(
			State.Track.artist,
			context.getString(R.string.trackProgress, formatDuration(State.Track.seek.toLong()), formatDuration(State.Track.duration)),
		)) else ""
		binding.miniProgress.max = State.Track.duration.toInt()
		binding.miniProgress.progress = State.Track.seek
		binding.miniPlayPause.showPlayState(State.isPlaying)
		// Renders come every second with the seek; the cover only needs loading for a new track.
		if (binding.miniCover.tag != State.Track.path) binding.miniCover.showCoverOf(State.Track.path)
	}

	// Whatever changed, the bar redraws from the saved state, which the service has settled by the
	// time the posted render runs.
	override fun receive(data: EventBus.EventData) {
		if (data !is SystemEvent || data.source == EVENT_SOURCE) return
		Moirai.MAIN.post { render() }
	}

	companion object {
		private const val EVENT_SOURCE = EventSource.MINI_PLAYER
	}
}
