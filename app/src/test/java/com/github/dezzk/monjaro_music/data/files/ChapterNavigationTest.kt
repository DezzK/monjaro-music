package com.github.dezzk.monjaro_music.data.files

import com.github.dezzk.monjaro_music.data.files.chapters.ParsedChapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChapterNavigationTest {

	private val chapters = listOf(
		Chapter(0, 0L, "Пролог"),
		Chapter(1, 60_000L, "Отъезд"),
		Chapter(2, 150_000L, ""),
	)
	private val duration = 200_000L

	@Test
	fun indexAtFindsTheChapterThatHasStarted() {
		assertEquals(0, chapters.indexAt(0L))
		assertEquals(0, chapters.indexAt(59_999L))
		assertEquals(1, chapters.indexAt(60_000L))
		assertEquals(2, chapters.indexAt(199_000L))
	}

	@Test
	fun aChapterEndsWhereTheNextStartsAndTheLastAtTheTrackEnd() {
		assertEquals(150_000L, chapters.endOf(1, duration))
		assertEquals(duration, chapters.endOf(2, duration))
	}

	@Test
	fun nextAfterIsNullInTheLastChapter() {
		assertEquals(150_000L, chapters.nextAfter(70_000L)?.startTime)
		assertNull(chapters.nextAfter(160_000L))
	}

	@Test
	fun previousRestartsTheChapterOrStepsBackWithinTheFirstSeconds() {
		assertEquals(60_000L, chapters.previousFor(90_000L)?.startTime) // well into chapter 2: its start
		assertEquals(0L, chapters.previousFor(62_000L)?.startTime) // 2 s into chapter 2: chapter 1
		assertNull(chapters.previousFor(3_000L)) // 3 s into the first chapter: the previous track
	}

	@Test
	fun chaptersFromAFileAreSortedAndCutAtTheTrackEnd() {
		val parsed = listOf(ParsedChapter(60_000L, "Two"), ParsedChapter(0L, "One"), ParsedChapter(500_000L, "Garbage"))

		val chapters = Chapter.from(parsed, duration)

		assertEquals(listOf(0L, 60_000L), chapters.map { it.startTime })
		assertEquals(listOf(0, 1), chapters.map { it.index })
	}
}
