package com.github.dezzk.monjaro_music.data.files.chapters

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** ID3 rules the ffmpeg fixtures cannot reach: their frames are small, in start order and UTF-8 or UTF-16 only. */
class Id3ChapterReaderTest {
	@get:Rule
	val temp = TemporaryFolder()

	private val late = ParsedChapter(5000, "Late")
	private val early = ParsedChapter(1000, "Early")

	@Test
	fun `top-level table of contents sets the order`() {
		val tag = Id3.tag(
			4,
			chapter("late", late),
			chapter("early", early),
			Id3.tableOfContents(4, "toc", topLevel = true, "late", "early"),
		)
		assertEquals(listOf(late, early), read(tag))
	}

	@Test
	fun `nested tables of contents are followed from the top-level one`() {
		val tag = Id3.tag(
			4,
			Id3.tableOfContents(4, "extras", topLevel = false, "early"),
			chapter("late", late),
			chapter("early", early),
			Id3.tableOfContents(4, "part", topLevel = false, "late", "early"),
			Id3.tableOfContents(4, "toc", topLevel = true, "part"),
		)
		assertEquals(listOf(late, early), read(tag))
	}

	@Test
	fun `without a table of contents chapters are sorted by start`() {
		assertEquals(listOf(early, late), read(Id3.tag(4, chapter("late", late), chapter("early", early))))
	}

	@Test
	fun `chapter without a title frame has an empty title`() {
		assertEquals(listOf(ParsedChapter(700, "")), read(Id3.tag(4, Id3.chapter(4, "ch0", 700))))
	}

	@Test
	fun `frame sizes are syncsafe in v2_4 and plain in v2_3`() {
		// Sizes over 127 are where the two encodings differ.
		val longTitle = "x".repeat(200)
		for (version in listOf(3, 4)) {
			val tag = Id3.tag(
				version,
				Id3.frame(version, "PRIV", ByteArray(300)),
				Id3.chapter(version, "ch0", 0, Id3.title(version, Id3.ISO_8859_1, longTitle.latin1())),
			)
			assertEquals("v2.$version", listOf(ParsedChapter(0, longTitle)), read(tag))
		}
	}

	@Test
	fun `extended header is skipped`() {
		val extendedHeaders = mapOf(
			// Size 6 not counting itself, two flag bytes, four bytes of padding size.
			3 to byteArrayOf(0, 0, 0, 6, 0, 0, 0, 0, 0, 0),
			// Syncsafe size 6 counting itself, one flag byte count, the flag byte.
			4 to byteArrayOf(0, 0, 0, 6, 1, 0),
		)
		for ((version, extendedHeader) in extendedHeaders) {
			val tag = Id3.tag(version, chapter("ch0", early, version), extendedHeader = extendedHeader)
			assertEquals("v2.$version", listOf(early), read(tag))
		}
	}

	@Test
	fun `title in each text encoding, up to its terminator`() {
		val bom = byteArrayOf(0xFF.toByte(), 0xFE.toByte())
		val titles = listOf("Café", "Часть 2", "Часть 3", "Часть 4")
		val encoded = listOf(
			Id3.ISO_8859_1 to titles[0].toByteArray(Charsets.ISO_8859_1) + byteArrayOf(0),
			Id3.UTF_16_WITH_BOM to bom + titles[1].toByteArray(Charsets.UTF_16LE) + byteArrayOf(0, 0),
			Id3.UTF_16BE to titles[2].toByteArray(Charsets.UTF_16BE) + byteArrayOf(0, 0),
			// v2.4 may list several strings; the first is the title.
			Id3.UTF_8 to titles[3].toByteArray() + byteArrayOf(0) + "second string".toByteArray(),
		)
		val frames = encoded.mapIndexed { i, (encoding, text) -> Id3.chapter(4, "ch$i", i * 1000, Id3.title(4, encoding, text)) }
		val expected = titles.mapIndexed { i, title -> ParsedChapter(i * 1000L, title) }
		assertEquals(expected, read(Id3.tag(4, *frames.toTypedArray())))
	}

	/** ASCII titles, so ISO-8859-1 suits both versions. */
	private fun chapter(id: String, chapter: ParsedChapter, version: Int = 4) =
		Id3.chapter(version, id, chapter.startMs.toInt(), Id3.title(version, Id3.ISO_8859_1, chapter.title.latin1()))

	private fun read(tag: ByteArray) = ChapterReader.read(temp.fileWith(tag, "tagged.mp3"))
}
