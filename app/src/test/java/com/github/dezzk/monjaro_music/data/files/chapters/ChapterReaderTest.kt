package com.github.dezzk.monjaro_music.data.files.chapters

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.ByteBuffer
import kotlin.random.Random

/** End-to-end reads of the files make-fixtures.sh produced, plus copies patched to reach other code paths. */
class ChapterReaderTest {
	@get:Rule
	val temp = TemporaryFolder()

	@Test
	fun `ID3v2_4 MP3 with UTF-8 titles`() {
		assertEquals(FIXTURE_CHAPTERS, ChapterReader.read(fixture("chapters-id3v24.mp3")))
	}

	@Test
	fun `ID3v2_3 MP3 with UTF-16 and Latin-1 titles`() {
		assertEquals(FIXTURE_CHAPTERS, ChapterReader.read(fixture("chapters-id3v23.mp3")))
	}

	@Test
	fun `M4B Nero chapters alone`() {
		assertEquals(FIXTURE_CHAPTERS, readM4b(m4b().withoutChapterTrack()))
	}

	@Test
	fun `M4B QuickTime chapter track alone`() {
		assertEquals(FIXTURE_CHAPTERS, readM4b(m4b().withoutNeroChapters()))
	}

	@Test
	fun `M4B chapter track with UTF-16 titles`() {
		val bytes = m4b().withoutNeroChapters()
		// Each sample keeps its size in the sample table; the shorter text leaves bytes the length field skips.
		val first = bytes.indexOf(byteArrayOf(0, 0x17) + "Глава".toByteArray())
		val last = bytes.indexOf(byteArrayOf(0, 5) + "Third".latin1())
		val bigEndianYo = byteArrayOf(0, 4, 0xFE.toByte(), 0xFF.toByte(), 0x04, 0x01)
		val littleEndianYa = byteArrayOf(0, 4, 0xFF.toByte(), 0xFE.toByte(), 0x2F, 0x04)
		val chapters = readM4b(bytes.overwrite(first, bigEndianYo).overwrite(last, littleEndianYa))
		assertEquals(listOf("Ё", FIXTURE_CHAPTERS[1].title, "Я"), chapters.map { it.title })
	}

	@Test
	fun `M4B chapter track with a version 1 mdhd`() {
		// Muxers switch to 64-bit times once a duration overflows 32 bits: about 27 hours at 44.1 kHz.
		val bytes = m4b().withoutNeroChapters()
		// The chapter track is the last trak, so its boxes are the last of each type.
		val (moov, trak, mdia, mdhd) = listOf("moov", "trak", "mdia", "mdhd").map { bytes.lastIndexOf(it.latin1()) - Int.SIZE_BYTES }
		val v0 = ByteBuffer.wrap(bytes, mdhd, MDHD_V0_SIZE)
		v0.position(mdhd + MDHD_V0_TIMESCALE)
		val timescale = v0.int
		val duration = v0.int
		val languageAndQuality = v0.int
		val v1 = ByteBuffer.allocate(MDHD_V1_SIZE).putInt(MDHD_V1_SIZE).put("mdhd".latin1()).putInt(0x01000000)
			.putLong(0).putLong(0).putInt(timescale).putLong(duration.toLong()).putInt(languageAndQuality).array()
		assertEquals(FIXTURE_CHAPTERS, readM4b(bytes.replaceBox(mdhd, MDHD_V0_SIZE, v1, listOf(moov, trak, mdia))))
	}

	@Test
	fun `M4B without ftyp is still read by its extension`() {
		val bytes = m4b().replaceUnique("ftyp", "free")
		assertEquals(FIXTURE_CHAPTERS, readM4b(bytes))
		assertEquals(emptyList<ParsedChapter>(), ChapterReader.read(temp.fileWith(bytes, "not-mp4.mp3")))
	}

	@Test
	fun `M4B prefers Nero chapters over the chapter track`() {
		val bytes = m4b()
		val neroTitle = bytes.indexOf("Third".latin1(), bytes.indexOf("chpl".latin1()))
		val chapters = readM4b(bytes.overwrite(neroTitle, "Fifth".latin1()))
		assertEquals(FIXTURE_CHAPTERS.dropLast(1) + ParsedChapter(3400, "Fifth"), chapters)
	}

	@Test
	fun `M4B moov box with a 64-bit size`() {
		val bytes = m4b().withoutNeroChapters()
		val moov = lastBoxStart(bytes, "moov")
		val size = ByteBuffer.wrap(bytes, moov, Int.SIZE_BYTES).int
		// Size 1, the type, then the real size as 64 bits: the header grows from 8 bytes to 16.
		val largeHeader = ByteBuffer.allocate(LARGE_BOX_HEADER_SIZE).putInt(1).put("moov".latin1())
			.putLong(size.toLong() + LARGE_BOX_HEADER_SIZE - BOX_HEADER_SIZE).array()
		val widened = bytes.copyOfRange(0, moov) + largeHeader + bytes.copyOfRange(moov + BOX_HEADER_SIZE, bytes.size)
		assertEquals(FIXTURE_CHAPTERS, readM4b(widened))
	}

	@Test
	fun `M4B moov box sized to the end of the file`() {
		val bytes = m4b().withoutNeroChapters()
		val moov = lastBoxStart(bytes, "moov")
		assertEquals(FIXTURE_CHAPTERS, readM4b(bytes.overwrite(moov, ByteArray(Int.SIZE_BYTES))))
	}

	@Test
	fun `Ogg Opus`() {
		assertEquals(FIXTURE_CHAPTERS, ChapterReader.read(fixture("chapters.opus")))
	}

	@Test
	fun `Ogg Vorbis`() {
		assertEquals(FIXTURE_CHAPTERS, ChapterReader.read(fixture("chapters.ogg")))
	}

	@Test
	fun `FLAC with lowercase keys on the last chapter`() {
		assertEquals(FIXTURE_CHAPTERS, ChapterReader.read(fixture("chapters.flac")))
	}

	@Test
	fun `FLAC behind an ID3 tag`() {
		val tag = Id3.tag(4, Id3.frame(4, "TIT2", byteArrayOf(0) + "Book".latin1()))
		val file = temp.fileWith(tag + fixture("chapters.flac").readBytes(), "tagged.flac")
		assertEquals(FIXTURE_CHAPTERS, ChapterReader.read(file))
	}

	@Test
	fun `files without chapters`() {
		val wave = "RIFF".latin1() + ByteArray(4) + "WAVEfmt ".latin1() + ByteArray(32)
		val midi = "MThd".latin1() + byteArrayOf(0, 0, 0, 6, 0, 0, 0, 1, 0, 96)
		val files = listOf(
			fixture("no-chapters.mp3"),
			temp.fileWith(wave, "silence.wav"),
			temp.fileWith(midi, "tune.midi"),
		)
		for (file in files) assertEquals(file.name, emptyList<ParsedChapter>(), ChapterReader.read(file))
	}

	@Test
	fun `damaged files give no chapters and no exception`() {
		val random = Random(42)
		val garbage = listOf("ID3".latin1() + byteArrayOf(4), "OggS".latin1(), "fLaC".latin1(), byteArrayOf(0, 0, 0, 24) + "ftyp".latin1())
			.mapIndexed { i, magic -> temp.fileWith(magic + random.nextBytes(2000), "garbage-$i.bin") }
		val truncated = listOf("chapters-id3v24.mp3" to 100, "chapters.m4b" to 1200, "chapters.opus" to 120, "chapters.flac" to 100)
			.map { (name, length) -> temp.fileWith(fixture(name).readBytes().copyOf(length), "truncated-$name") }
		val files = garbage + truncated + temp.fileWith(ByteArray(0), "empty.mp3") + File(temp.root, "missing.mp3")
		for (file in files) assertEquals(file.name, emptyList<ParsedChapter>(), ChapterReader.read(file))
	}

	private fun m4b() = fixture("chapters.m4b").readBytes()

	private fun readM4b(bytes: ByteArray) = ChapterReader.read(temp.fileWith(bytes, "patched.m4b"))

	private fun ByteArray.withoutNeroChapters() = replaceUnique("chpl", "free")

	private fun ByteArray.withoutChapterTrack() = replaceUnique("chap", "free")

	/** Puts [replacement] where the [oldSize]-byte box at [box] was, resizing the boxes that start at [ancestors]. */
	private fun ByteArray.replaceBox(box: Int, oldSize: Int, replacement: ByteArray, ancestors: List<Int>): ByteArray {
		val result = copyOfRange(0, box) + replacement + copyOfRange(box + oldSize, size)
		val buffer = ByteBuffer.wrap(result)
		for (ancestor in ancestors) buffer.putInt(ancestor, buffer.getInt(ancestor) + replacement.size - oldSize)
		return result
	}

	/** Where the box [type] starts, checking that it is the last box so resizing it moves no sample offsets. */
	private fun lastBoxStart(bytes: ByteArray, type: String): Int {
		val start = bytes.indexOf(type.latin1()) - Int.SIZE_BYTES
		assertEquals("$type is the last box", bytes.size, start + ByteBuffer.wrap(bytes, start, Int.SIZE_BYTES).int)
		return start
	}

	private companion object {
		const val BOX_HEADER_SIZE = 8
		const val LARGE_BOX_HEADER_SIZE = 16
		// Header, version and flags, two 32-bit times, timescale, duration, language and quality.
		const val MDHD_V0_SIZE = 32
		const val MDHD_V0_TIMESCALE = 20
		// The same with 64-bit times and duration.
		const val MDHD_V1_SIZE = 44
	}
}
