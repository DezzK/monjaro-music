package com.github.dezzk.monjaro_music.app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.core.content.ContextCompat
import com.github.dezzk.monjaro_music.R
import com.github.dezzk.monjaro_music.api.Chapter
import com.github.dezzk.monjaro_music.api.PlayQueueState
import com.github.dezzk.monjaro_music.api.PlayerState
import com.github.dezzk.monjaro_music.api.RadioState
import com.github.dezzk.monjaro_music.api.RadioStation
import com.github.dezzk.monjaro_music.api.Track
import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Idle
import com.github.dezzk.monjaro_music.cards.formatDuration
import com.github.dezzk.monjaro_music.cards.R as CardsR

/** Something made up to show a widget with, so that it can be set up while nothing plays. */
enum class WidgetSample {
	MUSIC, BOOK, RADIO,
	/** The music, paused. */
	PAUSED;

	fun player(context: Context): PlayerState = PlayerState(
		track = if (this == BOOK) book(context) else song(context),
		playing = this == MUSIC || this == BOOK,
		position = if (this == BOOK) CHAPTER_MILLIS * FIRST_CHAPTER + BOOK_POSITION else SONG_POSITION,
		queue = PlayQueueState(shuffle = false),
		radioShown = this == RADIO,
	)

	fun content(settings: WidgetSettings, hasRadio: Boolean, context: Context): WidgetContent {
		val content = WidgetContent.of(player(context), radio(context), hasRadio, settings.source, context)
		if (content.radio || this == BOOK) return content
		val queue = context.resources.getStringArray(R.array.widgetSampleQueue)
		return content.copy(next = queue.first(), list = SampleQueue(listOf(context.getString(R.string.widgetSampleTitle)) + queue))
	}

	/** What a widget with these [settings] shows; null when it hides. */
	fun face(size: WidgetSize, settings: WidgetSettings, night: Boolean, hasRadio: Boolean, context: Context): WidgetFace? {
		val content = content(settings, hasRadio, context)
		return if (settings.idle == Idle.HIDE && !content.playing) null else WidgetFace(size, settings, content, night)
	}

	private fun song(context: Context) = Track(
		path = SONG, title = context.getString(R.string.widgetSampleTitle), artist = context.getString(R.string.widgetSampleArtist), duration = SONG_MILLIS,
	)

	private fun book(context: Context): Track {
		val names = context.resources.getStringArray(R.array.widgetSampleChapters)
		return Track(
			path = BOOK_FILE, title = context.getString(R.string.widgetSampleBook), artist = context.getString(R.string.widgetSampleAuthor),
			duration = CHAPTER_MILLIS * (FIRST_CHAPTER + names.size),
			chapters = List(FIRST_CHAPTER) { Chapter(it, CHAPTER_MILLIS * it, "") } +
				names.mapIndexed { i, name -> Chapter(FIRST_CHAPTER + i, CHAPTER_MILLIS * (FIRST_CHAPTER + i), name) },
		)
	}

	private fun radio(context: Context): RadioState {
		val names = context.resources.getStringArray(R.array.widgetSampleStations)
		val stations = names.zip(FREQUENCIES) { name, frequency -> RadioStation(frequency = frequency, psName = name) }
		return RadioState(
			connection = RadioState.Connection.CONNECTED,
			station = stations.first().copy(radioText = context.getString(R.string.widgetSampleOnAir)),
			playing = this == RADIO,
			favorites = stations,
		)
	}

	private data class SampleQueue(val names: List<String>) : WidgetList {
		override val title get() = CardsR.string.queueTitle
		override val size get() = names.size
		override fun row(position: Int, context: Context) =
			WidgetList.Row(names[position], formatDuration(SONG_MILLIS + position * position * 7_000L), current = position == 0, command = null)
	}

	companion object {
		private const val SONG = "sample/song"
		private const val BOOK_FILE = "sample/book"
		private const val SONG_MILLIS = 225_000L
		private const val SONG_POSITION = 84_000L
		private const val CHAPTER_MILLIS = 1_900_000L
		private const val BOOK_POSITION = 728_000L
		/** The chapters before it have only numbers. */
		private const val FIRST_CHAPTER = 6
		private val FREQUENCIES = listOf(10180, 10420, 8910, 9560, 10700, 9680)

		/** The cover of a sample's track, as [WidgetRenderer] asks for it. */
		fun cover(path: String, side: Int, context: Context): Bitmap {
			val picture = ContextCompat.getDrawable(context, if (path == BOOK_FILE) R.drawable.widget_sample_book else R.drawable.widget_sample_music)!!
			return Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888).also {
				picture.setBounds(0, 0, side, side)
				picture.draw(Canvas(it))
			}
		}
	}
}
