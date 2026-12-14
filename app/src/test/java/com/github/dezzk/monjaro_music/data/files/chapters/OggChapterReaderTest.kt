package com.github.dezzk.monjaro_music.data.files.chapters

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** ffmpeg keeps small comment headers on one page; these streams split them the way big ones are split. */
class OggChapterReaderTest {
	@get:Rule
	val temp = TemporaryFolder()

	@Test
	fun `comment packet spread over several pages, with another stream interleaved`() {
		val longTitle = "Очень длинное название главы ".repeat(10).trim()
		val opusHead = "OpusHead".latin1() + byteArrayOf(1, 1, 0, 0, 0x40, 0x1F, 0, 0, 0, 0, 0)
		val opusTags = "OpusTags".latin1() +
			vorbisComments("CHAPTER000=00:00:00.000", "CHAPTER000NAME=$longTitle", "CHAPTER001=00:01:00.000", "CHAPTER001NAME=Short")
		val pages = pages(OPUS_SERIAL, opusHead, beginsStream = true) +
			pages(OTHER_SERIAL, "OtherHead".latin1(), beginsStream = true) +
			pages(OPUS_SERIAL, opusTags, segmentsPerPage = 1)
		assertTrue("the comment header spans several pages", pages.size - 2 > 1)

		val chapters = ChapterReader.read(temp.fileWith(concat(*pages.toTypedArray()), "split.opus"))
		assertEquals(listOf(ParsedChapter(0, longTitle), ParsedChapter(60_000, "Short")), chapters)
	}

	/** Lays [packet] out over pages of at most [segmentsPerPage] lacing values each. */
	private fun pages(serial: Int, packet: ByteArray, segmentsPerPage: Int = MAX_SEGMENTS, beginsStream: Boolean = false): List<ByteArray> {
		val lacing = List(packet.size / FULL_SEGMENT) { FULL_SEGMENT } + packet.size % FULL_SEGMENT
		var offset = 0
		return lacing.chunked(segmentsPerPage).mapIndexed { i, values ->
			val flags = (if (i > 0) CONTINUED_PACKET else 0) or (if (beginsStream && i == 0) BEGINNING_OF_STREAM else 0)
			val body = packet.copyOfRange(offset, offset + values.sum()).also { offset += it.size }
			// Granule position, sequence number and CRC stay zero; the reader does not look at them.
			val header = ByteBuffer.allocate(PAGE_HEADER_SIZE).order(ByteOrder.LITTLE_ENDIAN)
				.put("OggS".latin1()).put(0.toByte()).put(flags.toByte()).putLong(0).putInt(serial).putInt(0).putInt(0)
				.put(values.size.toByte())
			header.array() + ByteArray(values.size) { values[it].toByte() } + body
		}
	}

	private companion object {
		const val OPUS_SERIAL = 1
		const val OTHER_SERIAL = 2
		const val PAGE_HEADER_SIZE = 27
		const val FULL_SEGMENT = 255
		const val MAX_SEGMENTS = 255
		const val CONTINUED_PACKET = 0x01
		const val BEGINNING_OF_STREAM = 0x02
	}
}
