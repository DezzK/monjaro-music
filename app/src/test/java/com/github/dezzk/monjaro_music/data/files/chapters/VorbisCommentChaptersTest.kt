package com.github.dezzk.monjaro_music.data.files.chapters

import org.junit.Assert.assertEquals
import org.junit.Test

class VorbisCommentChaptersTest {
	@Test
	fun `keys ignore case and the number may have any length`() {
		val chapters = read(
			"chapter1=00:00:01.000", "Chapter1Name=One",
			"CHAPTER0002=00:00:02.000", "CHAPTER0002NAME=Two",
			"CHAPTER123456=00:00:03.000", "chapter123456name=Three",
		)
		assertEquals(listOf(ParsedChapter(1000, "One"), ParsedChapter(2000, "Two"), ParsedChapter(3000, "Three")), chapters)
	}

	@Test
	fun `times may have long hours and fractions of any length`() {
		val chapters = read("CHAPTER1=0:01:02", "CHAPTER2=100:00:00.5", "CHAPTER3=00:00:01.2345")
		assertEquals(listOf(1234L, 62_000L, 360_000_500L), chapters.map { it.startMs })
	}

	@Test
	fun `a start without a name keeps an empty title, a name without a start is dropped`() {
		val chapters = read("CHAPTER1=00:00:05.000", "CHAPTER2NAME=Orphan", "TITLE=Book")
		assertEquals(listOf(ParsedChapter(5000, "")), chapters)
	}

	@Test
	fun `chapters are ordered by start, not by number`() {
		val chapters = read("CHAPTER1=00:00:05.000", "CHAPTER1NAME=Second", "CHAPTER2=00:00:01.000", "CHAPTER2NAME=First")
		assertEquals(listOf("First", "Second"), chapters.map { it.title })
	}

	private fun read(vararg comments: String) = VorbisCommentChapters.read(ByteCursor(vorbisComments(*comments)))
}
