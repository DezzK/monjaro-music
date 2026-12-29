package com.github.dezzk.monjaro_music.app.widget

import android.content.Context
import com.github.dezzk.monjaro_music.R
import com.github.dezzk.monjaro_music.api.PlayerState
import com.github.dezzk.monjaro_music.api.RadioState
import com.github.dezzk.monjaro_music.api.RepeatMode
import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Source
import com.github.dezzk.monjaro_music.cards.TrackLabels
import com.github.dezzk.monjaro_music.cards.TrackPart
import com.github.dezzk.monjaro_music.cards.formatDuration
import com.github.dezzk.monjaro_music.cards.radio.RadioHeadline
import com.github.dezzk.monjaro_music.cards.upNextTitle
import com.github.dezzk.monjaro_music.files.FileMetadata
import java.io.File
import com.github.dezzk.monjaro_music.cards.R as CardsR

/**
 * What a widget shows, read from the player and the radio. Two equal contents look the same but for
 * the progress, which is kept apart: it changes every second.
 */
data class WidgetContent(
	val radio: Boolean = false,
	val title: String,
	val subtitle: String = "",
	/** The title is a status, not a name. */
	val titleMuted: Boolean = false,
	val playing: Boolean = false,
	/** There is only something to start, nothing to skip or to seek. */
	val alone: Boolean = false,
	/** The track whose cover to show. */
	val coverPath: String = "",
	/** "101.8" and "FM". */
	val frequency: String = "",
	val band: String = "",
	/** The length of the track or the chapter, "3:45"; empty when there is none to show. */
	val length: String = "",
	val next: String = "",
	val shuffle: Boolean = false,
	val repeat: RepeatMode = RepeatMode.OFF,
	/** How far the skip buttons jump. */
	val skipSeconds: Int = 0,
	/** Whether the station on the air is a favorite; null when there is none. */
	val favorite: Boolean? = null,
	/** The widget can go over from the music to the radio and back. */
	val canSwitch: Boolean = true,
	val list: WidgetList? = null,
) {
	/** There is no music yet: all a widget can do is open the player. */
	val empty: Boolean get() = alone && !radio

	val outline get() = WidgetOutline(
		radio = radio,
		alone = alone,
		title = title,
		// The radio's second line comes and goes with every song; the title must not jump with it.
		hasSubtitle = radio || subtitle.isNotEmpty(),
		length = length,
		hasNext = next.isNotEmpty(),
		hasList = list != null,
		canSwitch = canSwitch,
		hasStation = favorite != null,
	)

	companion object {
		/** May read the next track's tags from its file: call it off the main thread. */
		fun of(player: PlayerState, radio: RadioState, hasRadio: Boolean, source: Source, context: Context): WidgetContent {
			val content = if (hasRadio && showsRadio(player, source)) ofRadio(radio, context) else ofMusic(player, context)
			return content.copy(canSwitch = hasRadio && source == Source.ANY)
		}

		/** Whether a widget that follows [source] shows the radio now, on a head unit that has one. */
		fun showsRadio(player: PlayerState, source: Source): Boolean = when (source) {
			Source.ANY -> player.radioShown
			Source.MUSIC -> false
			Source.RADIO -> true
		}

		private fun ofMusic(state: PlayerState, context: Context): WidgetContent {
			val track = state.track
			if (!track.isSet) return WidgetContent(
				title = context.getString(CardsR.string.nothingPlaying),
				subtitle = context.getString(R.string.widgetNothingPlayingHint),
				titleMuted = true,
				alone = true,
			)

			val part = TrackPart.of(state)
			val chapter = part.chapter?.let { track.chapters[it] }
			return WidgetContent(
				title = if (chapter != null) TrackLabels.chapterTitle(chapter, context) else track.title,
				subtitle = if (chapter != null) TrackLabels.joined(listOf(track.title, track.artist)) else track.artist,
				playing = state.playing,
				coverPath = track.path,
				length = if (part.length > 0) formatDuration(part.length) else "",
				next = nextTitle(state, part, context),
				shuffle = state.queue.shuffle,
				repeat = state.queue.repeat,
				skipSeconds = state.skipSeconds,
				list = if (part.chapter != null) WidgetList.Chapters(track, part.chapter!!) else WidgetList.Queue.of(state),
			)
		}

		private fun nextTitle(state: PlayerState, part: TrackPart, context: Context): String {
			// No screen may have read the next track's tags yet; once read they stay in the cache.
			state.queue.next?.takeUnless { state.queue.shuffle }?.let { FileMetadata.getMetadata(File(it)) }
			return upNextTitle(state, part, context)
		}

		private fun ofRadio(state: RadioState, context: Context): WidgetContent {
			val headline = RadioHeadline.of(state, context)
			val station = state.tuned?.takeIf { state.connection == RadioState.Connection.CONNECTED }
			return WidgetContent(
				radio = true,
				title = headline.title,
				subtitle = headline.text,
				titleMuted = headline.titleMuted,
				playing = state.playing,
				alone = station == null,
				frequency = headline.frequency,
				band = state.band.name,
				favorite = station?.let(state::isFavorite),
				list = if (station == null) null else WidgetList.Stations.of(state),
			)
		}
	}
}
