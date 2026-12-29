package com.github.dezzk.monjaro_music.app.widget

import android.content.Context
import androidx.annotation.StringRes
import com.github.dezzk.monjaro_music.R
import com.github.dezzk.monjaro_music.api.PlayerState
import com.github.dezzk.monjaro_music.api.RadioState
import com.github.dezzk.monjaro_music.api.RadioStation
import com.github.dezzk.monjaro_music.api.Track
import com.github.dezzk.monjaro_music.api.endOf
import com.github.dezzk.monjaro_music.cards.TrackLabels
import com.github.dezzk.monjaro_music.cards.formatDuration
import com.github.dezzk.monjaro_music.cards.radio.RadioHeadline
import com.github.dezzk.monjaro_music.files.FileMetadata
import java.io.File
import com.github.dezzk.monjaro_music.cards.R as CardsR

/**
 * The list beside the player. A launcher cannot be told to scroll it without doing so again at every
 * update, so what is on now comes first and what was before it comes last.
 */
interface WidgetList {
	@get:StringRes
	val title: Int
	val size: Int

	/** May read a file: call it off the main thread. */
	fun row(position: Int, context: Context): Row

	data class Row(
		val name: String,
		/** The length of a track, or the frequency of a station. */
		val side: String,
		val current: Boolean,
		/** What a tap does; null in a sample. */
		val command: WidgetCommand?,
	)

	data class Queue(val tracks: List<String>, val current: Int?) : WidgetList {
		override val title get() = CardsR.string.queueTitle
		override val size get() = tracks.size

		override fun row(position: Int, context: Context): Row {
			val index = (position + (current ?: 0)) % size
			val path = tracks[index]
			val metadata = FileMetadata.getMetadata(File(path))
			return Row(TrackLabels.title(path, metadata), TrackLabels.duration(metadata), index == current, WidgetCommand.PlayTrack(path))
		}

		companion object {
			fun of(state: PlayerState): Queue? {
				val tracks = state.queue.tracks
				if (tracks.isEmpty()) return null
				return Queue(tracks, tracks.indexOf(state.track.path).takeIf { it >= 0 })
			}
		}
	}

	data class Chapters(val track: Track, val current: Int) : WidgetList {
		override val title get() = R.string.widgetChapters
		override val size get() = track.chapters.size

		override fun row(position: Int, context: Context): Row {
			val index = (position + current) % size
			val chapter = track.chapters[index]
			val length = track.chapters.endOf(index, track.duration) - chapter.startTime
			return Row(TrackLabels.chapterTitle(chapter, context), formatDuration(length), index == current, WidgetCommand.PlayChapter(chapter.startTime))
		}
	}

	/** The favorites keep their order, as on the radio's own screen. */
	data class Stations(val favorites: List<RadioStation>, val current: Int?) : WidgetList {
		override val title get() = R.string.widgetFavorites
		override val size get() = favorites.size

		override fun row(position: Int, context: Context): Row {
			val station = favorites[position]
			val frequency = station.band?.format(station.frequency).orEmpty()
			return Row(RadioHeadline.stationName(station, context), frequency, position == current, WidgetCommand.PlayStation(station.frequency))
		}

		companion object {
			fun of(state: RadioState): Stations? {
				if (state.favorites.isEmpty()) return null
				return Stations(state.favorites, state.favorites.indexOfFirst(state::isCurrent).takeIf { it >= 0 })
			}
		}
	}
}
