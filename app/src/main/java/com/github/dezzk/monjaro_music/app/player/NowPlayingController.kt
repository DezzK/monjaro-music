package com.github.dezzk.monjaro_music.app.player

import android.content.Context
import android.media.AudioManager
import android.view.View
import android.widget.SeekBar
import androidx.core.content.ContextCompat
import com.github.dezzk.monjaro_music.R
import com.github.dezzk.monjaro_music.app.TrackLabels
import com.github.dezzk.monjaro_music.app.library.LibraryMode
import com.github.dezzk.monjaro_music.core.Moirai
import com.github.dezzk.monjaro_music.core.OnSeekBarChangeListener
import com.github.dezzk.monjaro_music.core.evt.EventBus
import com.github.dezzk.monjaro_music.core.ext.formatDuration
import com.github.dezzk.monjaro_music.data.EventSource
import com.github.dezzk.monjaro_music.data.EventType
import com.github.dezzk.monjaro_music.data.PlayQueue
import com.github.dezzk.monjaro_music.data.State
import com.github.dezzk.monjaro_music.data.SystemEvent
import com.github.dezzk.monjaro_music.data.files.FileCache
import com.github.dezzk.monjaro_music.data.files.endOf
import com.github.dezzk.monjaro_music.data.files.indexAt
import com.github.dezzk.monjaro_music.databinding.NowPlayingCardBinding

/**
 * The now playing card: cover, titles, seek bar, transport, volume and what plays next.
 * With chapters the seek bar covers the current chapter and a thin bar under it shows the whole book.
 */
class NowPlayingController(
	private val binding: NowPlayingCardBinding,
	private val navigator: Navigator,
) : EventBus.Subscriber {

	interface Navigator {
		fun openCover()
		fun openChapters()
		fun openQueue()
	}

	private val context: Context = binding.root.context
	private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

	private var playing = State.isPlaying
	private var draggingSeek = false
	private var draggingVolume = false

	// The part of the track the seek bar covers: the current chapter, or the whole track.
	private var rangeStart = 0L
	private var rangeEnd = 0L
	private var chapterIndex = NO_CHAPTER

	private val volumePoll = object : Runnable {
		override fun run() {
			renderVolume()
			Moirai.MAIN.postDelayed(this, VOLUME_POLL_MILLIS)
		}
	}

	fun initialize() {
		EventBus.subscribe(this)

		binding.cover.clipToOutline = true
		binding.cover.setOnClickListener { navigator.openCover() }
		binding.chapterChip.setOnClickListener { navigator.openChapters() }
		binding.upNext.setOnClickListener { navigator.openQueue() }

		binding.seekBar.setOnSeekBarChangeListener(object : OnSeekBarChangeListener {
			override fun onStartTrackingTouch(p0: SeekBar?) {
				draggingSeek = true
			}

			override fun onProgressChanged(p0: SeekBar?, p1: Int, p2: Boolean) {
				if (p2) binding.position.text = formatDuration(p1.toLong())
			}

			override fun onStopTrackingTouch(p0: SeekBar?) {
				draggingSeek = false
				PlaybackManager.requestSeek(EVENT_SOURCE, rangeStart + binding.seekBar.progress)
			}
		})

		binding.playPause.setOnClickListener {
			val play = !playing
			EventBus.send(SystemEvent(EVENT_SOURCE, if (play) EventType.PLAY else EventType.PAUSE))
			setPlaying(play)
		}
		binding.next.setOnClickListener {
			EventBus.send(SystemEvent(EVENT_SOURCE, EventType.PLAY_NEXT))
			setPlaying(true)
		}
		binding.previous.setOnClickListener {
			EventBus.send(SystemEvent(EVENT_SOURCE, EventType.PLAY_PREVIOUS))
			setPlaying(true)
		}
		binding.next.setOnLongClickListener {
			EventBus.send(SystemEvent(EVENT_SOURCE, EventType.FF))
			true
		}
		binding.previous.setOnLongClickListener {
			EventBus.send(SystemEvent(EVENT_SOURCE, EventType.RW))
			true
		}
		binding.shuffle.setOnClickListener {
			EventBus.send(SystemEvent(EVENT_SOURCE, EventType.CYCLE_SHUFFLE))
			renderModes()
			renderUpNext()
		}
		binding.repeat.setOnClickListener {
			EventBus.send(SystemEvent(EVENT_SOURCE, EventType.CYCLE_REPEAT))
			renderModes()
			renderUpNext()
		}

		binding.volume.min = audioManager.getStreamMinVolume(VOLUME_STREAM)
		binding.volume.max = audioManager.getStreamMaxVolume(VOLUME_STREAM)
		binding.volume.setOnSeekBarChangeListener(object : OnSeekBarChangeListener {
			override fun onStartTrackingTouch(p0: SeekBar?) {
				draggingVolume = true
			}

			override fun onProgressChanged(p0: SeekBar?, p1: Int, p2: Boolean) {
				if (!p2) return
				audioManager.setStreamVolume(VOLUME_STREAM, p1, 0)
				binding.volumeValue.text = p1.toString()
			}

			override fun onStopTrackingTouch(p0: SeekBar?) {
				draggingVolume = false
			}
		})

		renderTrack()
		renderVolume()
	}

	fun release() {
		EventBus.unsubscribe(this)
		stopVolumePolling()
	}

	// The volume can change from the steering wheel or the system bar: follow it while visible.
	fun startVolumePolling() {
		Moirai.MAIN.removeCallbacks(volumePoll)
		Moirai.MAIN.post(volumePoll)
	}

	fun stopVolumePolling() {
		Moirai.MAIN.removeCallbacks(volumePoll)
	}

	/** Marks the control that opened what the library card shows now. */
	fun showOpenMode(mode: LibraryMode) {
		binding.cover.foreground = if (mode == LibraryMode.COVER) ContextCompat.getDrawable(context, R.drawable.cover_ring) else null
		binding.chapterChip.isActivated = mode == LibraryMode.CHAPTERS
		binding.queuePill.isActivated = mode == LibraryMode.QUEUE
	}

	private fun setPlaying(play: Boolean) {
		playing = play
		binding.playPause.showPlayState(play)
	}

	private fun renderTrack() {
		val hasTrack = State.Track.isSet
		binding.title.text = if (hasTrack) State.Track.title else context.getString(R.string.nothingPlaying)
		binding.artist.text = if (hasTrack) State.Track.artist else context.getString(R.string.nothingPlayingHint)
		binding.artist.visibility = if (binding.artist.text.isEmpty()) View.GONE else View.VISIBLE
		binding.seekBar.isEnabled = hasTrack
		binding.seekBar.thumb.mutate().alpha = if (hasTrack) OPAQUE else TRANSPARENT

		val folder = FileCache.getMediaPathsByPath(State.Track.path)
		val number = folder.indexOf(State.Track.path)
		binding.subtitle.text = if (hasTrack) TrackLabels.joined(listOf(
			State.Track.album,
			if (number >= 0) context.getString(R.string.trackOf, number + 1, folder.size) else "",
		)) else ""

		val chapters = State.Track.chapters
		binding.bookRow.visibility = if (State.Track.hasChapters) View.VISIBLE else View.GONE
		binding.bookProgress.setChapters(chapters.indices.map { chapters.endOf(it, State.Track.duration) - chapters[it].startTime })

		chapterIndex = NO_CHAPTER
		binding.cover.showCoverOf(State.Track.path)
		renderModes()
		setPlaying(playing)
		renderSeek()
		renderUpNext()
	}

	private fun renderSeek() {
		// While a finger holds the thumb the range stays put, or the drop would land in another chapter.
		if (draggingSeek) return
		val seek = State.Track.seek.toLong()
		val chapters = State.Track.chapters

		if (State.Track.hasChapters) {
			val index = chapters.indexAt(seek)
			if (index != chapterIndex) {
				chapterIndex = index
				val chapter = chapters[index]
				rangeStart = chapter.startTime
				rangeEnd = chapters.endOf(index, State.Track.duration)
				binding.chapterChip.text = TrackLabels.chapterOfCount(chapter, chapters.size, context)
				renderUpNext()
			}
			binding.bookProgress.setPosition(seek)
			binding.bookText.text = context.getString(R.string.bookProgress, formatDuration(seek), formatDuration(State.Track.duration))
		} else {
			rangeStart = 0L
			rangeEnd = State.Track.duration
		}

		binding.chapterChip.visibility = if (State.Track.hasChapters) View.VISIBLE else View.GONE
		binding.subtitle.visibility = if (State.Track.hasChapters || binding.subtitle.text.isEmpty()) View.GONE else View.VISIBLE

		val length = (rangeEnd - rangeStart).coerceAtLeast(0L)
		binding.seekBar.max = length.toInt()
		// The time under the bar is the bar's own position, as while dragging, so the two never disagree.
		val progress = (seek - rangeStart).coerceIn(0L, length)
		binding.seekBar.progress = progress.toInt()
		binding.position.text = if (State.Track.isSet) formatDuration(progress) else context.getString(R.string.blankTime)
		binding.duration.text = if (State.Track.isSet) formatDuration(length) else context.getString(R.string.blankTime)
	}

	private fun renderModes() {
		binding.shuffle.isActivated = State.queue.shuffle
		val repeat = State.queue.repeat
		binding.repeat.isActivated = repeat != PlayQueue.RepeatMode.INACTIVE
		binding.repeat.setImageResource(if (repeat == PlayQueue.RepeatMode.REPEAT_ONE) R.drawable.ic_repeat_one else R.drawable.ic_repeat)
	}

	private fun renderUpNext() {
		binding.queuePill.text = context.getString(R.string.queuePill, State.queue.size)

		val chapters = State.Track.chapters
		if (State.Track.hasChapters && chapterIndex in 0 until chapters.size - 1) {
			binding.upNextTitle.text = TrackLabels.chapterWithNumber(chapters[chapterIndex + 1], context)
			return
		}

		val nextPath = State.queue.peekNext()
		binding.upNextTitle.text = when {
			State.queue.shuffle -> context.getString(R.string.upNextShuffle)
			nextPath == null -> context.getString(R.string.upNextEnd)
			else -> TrackLabels.quickTitle(nextPath)
		}
	}

	private fun renderVolume() {
		if (draggingVolume) return
		val volume = audioManager.getStreamVolume(VOLUME_STREAM)
		binding.volume.progress = volume
		binding.volumeValue.text = volume.toString()
	}

	override fun receive(data: EventBus.EventData) {
		if (data !is SystemEvent || data.source == EVENT_SOURCE) return

		Moirai.MAIN.post {
			when (data.type) {
				EventType.PLAY, EventType.PLAY_ITEM, EventType.PLAY_NEXT, EventType.PLAY_PREVIOUS,
				EventType.PLAY_SELECTED, EventType.PLAY_FROM_QUEUE -> setPlaying(true)
				EventType.PAUSE -> setPlaying(false)
				EventType.METADATA_UPDATE -> renderTrack()
				EventType.SEEK_UPDATE -> renderSeek()
				EventType.QUEUE_CHANGED -> renderUpNext()
			}
		}
	}

	companion object {
		private const val EVENT_SOURCE = EventSource.CONTROLS
		private const val VOLUME_STREAM = AudioManager.STREAM_MUSIC
		private const val VOLUME_POLL_MILLIS = 500L
		private const val NO_CHAPTER = -1
		private const val OPAQUE = 255
		private const val TRANSPARENT = 0
	}
}
