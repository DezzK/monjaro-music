package com.github.dezzk.monjaro_music.cards

import android.content.Context
import com.github.dezzk.monjaro_music.api.PlayerState
import com.github.dezzk.monjaro_music.api.endOf
import com.github.dezzk.monjaro_music.api.indexAt

/** The part of the track a progress bar covers: the current chapter, or without chapters the whole track. */
data class TrackPart(
	/** The number of the chapter among the track's; null when it has none. */
	val chapter: Int?,
	val start: Long,
	val end: Long,
) {
	val length: Long get() = (end - start).coerceAtLeast(0L)

	/** How far into the part the track's [position] is. */
	fun progress(position: Long): Long = (position - start).coerceIn(0L, length)

	companion object {
		fun of(state: PlayerState): TrackPart {
			val track = state.track
			if (!track.hasChapters) return TrackPart(null, 0L, track.duration)
			val index = track.chapters.indexAt(state.position)
			return TrackPart(index, track.chapters[index].startTime, track.chapters.endOf(index, track.duration))
		}
	}
}

/** What plays after the current part, by its title: the next chapter, the next track, or why there is none to name. */
fun upNextTitle(state: PlayerState, part: TrackPart, context: Context): String {
	val nextChapter = part.chapter?.let { state.track.chapters.getOrNull(it + 1) }
	val nextPath = state.queue.next
	return when {
		nextChapter != null -> TrackLabels.chapterWithNumber(nextChapter, context)
		state.queue.shuffle -> context.getString(R.string.upNextShuffle)
		nextPath == null -> context.getString(R.string.upNextEnd)
		else -> TrackLabels.quickTitle(nextPath)
	}
}
