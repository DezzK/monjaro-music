package com.github.dezzk.monjaro_music.files

import com.github.dezzk.monjaro_music.files.chapters.ParsedChapter
import org.junit.Assert.assertEquals
import org.junit.Test

class ChapterListTest {

	@Test
	fun chaptersFromAFileAreSortedAndCutAtTheTrackEnd() {
		val parsed = listOf(ParsedChapter(60_000L, "Two"), ParsedChapter(0L, "One"), ParsedChapter(500_000L, "Garbage"))

		val chapters = ChapterList.from(parsed, 200_000L)

		assertEquals(listOf(0L, 60_000L), chapters.map { it.startTime })
		assertEquals(listOf(0, 1), chapters.map { it.index })
	}
}
