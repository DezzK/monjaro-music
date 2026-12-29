package com.github.dezzk.monjaro_music.cards

import com.github.dezzk.monjaro_music.api.Chapter
import com.github.dezzk.monjaro_music.api.PlayerState
import com.github.dezzk.monjaro_music.api.Track
import org.junit.Assert.assertEquals
import org.junit.Test

class TrackPartTest {

	private val book = Track(duration = 240_000L, chapters = listOf(Chapter(0, 0L, "One"), Chapter(1, 60_000L, "Two"), Chapter(2, 150_000L, "Three")))

	@Test
	fun trackWithoutChaptersIsOnePart() {
		val part = TrackPart.of(PlayerState(Track(duration = 200_000L), position = 50_000L))
		assertEquals(TrackPart(null, 0L, 200_000L), part)
		assertEquals(50_000L, part.progress(50_000L))
	}

	@Test
	fun partIsTheChapterThatPlays() {
		assertEquals(TrackPart(1, 60_000L, 150_000L), TrackPart.of(PlayerState(book, position = 60_000L)))
		assertEquals(TrackPart(2, 150_000L, 240_000L), TrackPart.of(PlayerState(book, position = 200_000L)))
	}

	/** One chapter for the whole track tells nothing the track does not. */
	@Test
	fun singleChapterDoesNotCount() {
		val track = Track(duration = 200_000L, chapters = listOf(Chapter(0, 0L, "All")))
		assertEquals(null, TrackPart.of(PlayerState(track)).chapter)
	}

	@Test
	fun progressStaysInsideThePart() {
		val part = TrackPart(1, 60_000L, 150_000L)
		assertEquals(0L, part.progress(10_000L))
		assertEquals(30_000L, part.progress(90_000L))
		assertEquals(90_000L, part.progress(500_000L))
	}

	/** Until the length of a track is known its end is before its start. */
	@Test
	fun unknownLengthIsZero() {
		assertEquals(0L, TrackPart(1, 60_000L, 0L).length)
	}
}
