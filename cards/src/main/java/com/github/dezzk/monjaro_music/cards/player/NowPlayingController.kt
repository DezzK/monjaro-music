package com.github.dezzk.monjaro_music.cards.player

import android.content.Context
import android.view.View
import android.widget.SeekBar
import androidx.core.content.ContextCompat
import com.github.dezzk.monjaro_music.api.Player
import com.github.dezzk.monjaro_music.api.PlayerState
import com.github.dezzk.monjaro_music.api.RepeatMode
import com.github.dezzk.monjaro_music.api.endOf
import com.github.dezzk.monjaro_music.api.indexAt
import com.github.dezzk.monjaro_music.api.togglePlay
import com.github.dezzk.monjaro_music.cards.OnSeekBarChangeListener
import com.github.dezzk.monjaro_music.cards.R
import com.github.dezzk.monjaro_music.cards.TrackLabels
import com.github.dezzk.monjaro_music.cards.databinding.NowPlayingCardBinding
import com.github.dezzk.monjaro_music.cards.formatDuration
import com.github.dezzk.monjaro_music.cards.library.LibraryMode
import com.github.dezzk.monjaro_music.files.FileCache
import com.github.dezzk.monjaro_music.files.FileMetadata
import com.github.dezzk.monjaro_music.files.Moirai
import java.io.File

/**
 * The now playing card: cover, titles, seek bar, transport, volume ([VolumeControl]) and what plays next.
 * With chapters the seek bar covers the current chapter and a thin bar under it shows the whole book.
 */
class NowPlayingController(
	private val binding: NowPlayingCardBinding,
	private val player: Player,
	private val navigator: Navigator,
) : Player.Listener {

	interface Navigator {
		fun openCover()
		fun openChapters()
		fun openQueue()
	}

	private val context: Context = binding.root.context
	private val volume = VolumeControl(binding.volumeRow)

	private var shown = PlayerState()
	private var draggingSeek = false
	// Puts the bar back where the track is, if letting go of the thumb moved nothing.
	private val settleSeek = Runnable { renderSeek() }

	// The part of the track the seek bar covers: the current chapter, or the whole track.
	private var rangeStart = 0L
	private var rangeEnd = 0L
	private var chapterIndex = NO_CHAPTER

	/** The next track whose tags were asked for last. */
	private var tagsAskedFor: String? = null

	fun initialize() {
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
				player.seekTo(rangeStart + binding.seekBar.progress)
				binding.seekBar.postDelayed(settleSeek, SEEK_SETTLE_MILLIS)
			}
		})

		binding.playPause.setOnClickListener { player.togglePlay() }
		binding.next.setOnClickListener { player.next() }
		binding.previous.setOnClickListener { player.previous() }
		binding.next.setOnLongClickListener {
			player.skipForward()
			true
		}
		binding.previous.setOnLongClickListener {
			player.skipBack()
			true
		}
		binding.shuffle.setOnClickListener { player.toggleShuffle() }
		binding.repeat.setOnClickListener { player.cycleRepeat() }

		volume.initialize()
		render()
		player.addListener(this)
	}

	fun release() {
		player.removeListener(this)
		binding.seekBar.removeCallbacks(settleSeek)
		stopVolumePolling()
	}

	fun startVolumePolling() = volume.startPolling()

	fun stopVolumePolling() = volume.stopPolling()

	/** Marks the control that opened what the library card shows now. */
	fun showOpenMode(mode: LibraryMode) {
		binding.cover.foreground = if (mode == LibraryMode.COVER) ContextCompat.getDrawable(context, R.drawable.cover_ring) else null
		binding.chapterChip.isActivated = mode == LibraryMode.CHAPTERS
		binding.queuePill.isActivated = mode == LibraryMode.QUEUE
	}

	override fun onPlayerChanged(state: PlayerState) {
		val before = shown
		shown = state
		if (state.track != before.track) {
			render()
			return
		}
		if (state.playing != before.playing) renderPlaying()
		if (state.queue !== before.queue) {
			renderModes()
			renderUpNext()
		}
		if (state.position != before.position) renderSeek()
	}

	private fun render() {
		renderTrack()
		renderPlaying()
		renderModes()
		renderSeek()
		renderUpNext()
	}

	private fun renderPlaying() = binding.playPause.showPlayState(shown.playing)

	private fun renderTrack() {
		val track = shown.track
		val hasTrack = track.isSet
		binding.title.text = if (hasTrack) track.title else context.getString(R.string.nothingPlaying)
		binding.artist.text = if (hasTrack) track.artist else context.getString(R.string.nothingPlayingHint)
		binding.artist.visibility = if (binding.artist.text.isEmpty()) View.GONE else View.VISIBLE
		binding.seekBar.isEnabled = hasTrack
		binding.seekBar.thumb.mutate().alpha = if (hasTrack) OPAQUE else TRANSPARENT

		val folder = FileCache.getMediaPathsByPath(track.path)
		val number = folder.indexOf(track.path)
		binding.subtitle.text = if (hasTrack) TrackLabels.joined(listOf(
			track.album,
			if (number >= 0) context.getString(R.string.trackOf, number + 1, folder.size) else "",
		)) else ""

		val chapters = track.chapters
		binding.bookRow.visibility = if (track.hasChapters) View.VISIBLE else View.GONE
		binding.bookProgress.setChapters(chapters.indices.map { chapters.endOf(it, track.duration) - chapters[it].startTime })

		chapterIndex = NO_CHAPTER
		binding.cover.showCoverOf(track.path)
	}

	private fun renderSeek() {
		// While a finger holds the thumb the range stays put, or the drop would land in another chapter.
		if (draggingSeek) return
		val track = shown.track
		val seek = shown.position
		val chapters = track.chapters

		if (track.hasChapters) {
			val index = chapters.indexAt(seek)
			if (index != chapterIndex) {
				chapterIndex = index
				val chapter = chapters[index]
				rangeStart = chapter.startTime
				rangeEnd = chapters.endOf(index, track.duration)
				binding.chapterChip.text = TrackLabels.chapterOfCount(chapter, chapters.size, context)
				renderUpNext()
			}
			binding.bookProgress.setPosition(seek)
			binding.bookText.text = context.getString(R.string.bookProgress, formatDuration(seek), formatDuration(track.duration))
		} else {
			rangeStart = 0L
			rangeEnd = track.duration
		}

		binding.chapterChip.visibility = if (track.hasChapters) View.VISIBLE else View.GONE
		binding.subtitle.visibility = if (track.hasChapters || binding.subtitle.text.isEmpty()) View.GONE else View.VISIBLE

		val length = (rangeEnd - rangeStart).coerceAtLeast(0L)
		binding.seekBar.max = length.toInt()
		// The time under the bar is the bar's own position, as while dragging, so the two never disagree.
		val progress = (seek - rangeStart).coerceIn(0L, length)
		binding.seekBar.progress = progress.toInt()
		binding.position.text = if (track.isSet) formatDuration(progress) else context.getString(R.string.blankTime)
		binding.duration.text = if (track.isSet) formatDuration(length) else context.getString(R.string.blankTime)
	}

	private fun renderModes() {
		binding.shuffle.isActivated = shown.queue.shuffle
		val repeat = shown.queue.repeat
		binding.repeat.isActivated = repeat != RepeatMode.OFF
		binding.repeat.setImageResource(if (repeat == RepeatMode.ONE) R.drawable.ic_repeat_one else R.drawable.ic_repeat)
	}

	private fun renderUpNext() {
		binding.queuePill.text = context.getString(R.string.queuePill, shown.queue.tracks.size)

		val chapters = shown.track.chapters
		if (shown.track.hasChapters && chapterIndex in 0 until chapters.size - 1) {
			binding.upNextTitle.text = TrackLabels.chapterWithNumber(chapters[chapterIndex + 1], context)
			return
		}

		val nextPath = shown.queue.next
		if (nextPath != null && !shown.queue.shuffle) readTags(nextPath)
		binding.upNextTitle.text = when {
			shown.queue.shuffle -> context.getString(R.string.upNextShuffle)
			nextPath == null -> context.getString(R.string.upNextEnd)
			else -> TrackLabels.quickTitle(nextPath)
		}
	}

	/** No list on the screen may have read the next track yet: it stands under its file name until then. */
	private fun readTags(path: String) {
		if (path == tagsAskedFor) return
		tagsAskedFor = path
		if (FileMetadata.getCachedMetadata(File(path)) != null) return
		Moirai.BG.post {
			FileMetadata.getMetadata(File(path))
			Moirai.MAIN.post { renderUpNext() }
		}
	}

	companion object {
		private const val NO_CHAPTER = -1
		private const val OPAQUE = 255
		private const val TRANSPARENT = 0

		// Time enough for the player to answer, even one in another app.
		private const val SEEK_SETTLE_MILLIS = 300L
	}
}
