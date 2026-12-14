package com.github.dezzk.monjaro_music.data.files.chapters

import java.io.ByteArrayOutputStream
import java.io.RandomAccessFile

/**
 * Chapters in the comment header of an Ogg Opus or Ogg Vorbis stream. The comment header is the
 * stream's second packet, and a packet may span several pages, so it is put back together from the
 * pages' lacing values.
 */
internal object OggChapterReader {
	private val CAPTURE_PATTERN = "OggS".asciiBytes()
	private const val PAGE_HEADER_SIZE = 27
	private const val SERIAL_OFFSET = 14
	private const val SEGMENT_COUNT_OFFSET = 26
	/** A lacing value under this ends a packet; this exact value means the packet goes on. */
	private const val FULL_SEGMENT = 255

	private const val IDENTIFICATION_PACKET = 0
	private const val COMMENT_PACKET = 1

	private val OPUS_HEAD = "OpusHead".asciiBytes()
	private val OPUS_TAGS = "OpusTags".asciiBytes()
	// Vorbis headers open with their packet type, 1 or 3, and the codec name.
	private val VORBIS_IDENTIFICATION = byteArrayOf(1) + "vorbis".asciiBytes()
	private val VORBIS_COMMENT = byteArrayOf(3) + "vorbis".asciiBytes()

	fun matches(head: ByteArray): Boolean = head.startsWith(CAPTURE_PATTERN)

	fun read(input: RandomAccessFile, start: Long): List<ParsedChapter> {
		val packets = firstPackets(input, start, COMMENT_PACKET + 1)
		val identification = packets[IDENTIFICATION_PACKET]
		val comment = packets[COMMENT_PACKET]
		val commentsStart = when {
			identification.startsWith(OPUS_HEAD) && comment.startsWith(OPUS_TAGS) -> OPUS_TAGS.size
			identification.startsWith(VORBIS_IDENTIFICATION) && comment.startsWith(VORBIS_COMMENT) -> VORBIS_COMMENT.size
			else -> return emptyList()
		}
		return VorbisCommentChapters.read(ByteCursor(comment, commentsStart))
	}

	/** The first [count] packets of the first logical stream; pages of other streams are skipped. */
	private fun firstPackets(input: RandomAccessFile, start: Long, count: Int): List<ByteArray> {
		val packets = ArrayList<ByteArray>(count)
		val packet = ByteArrayOutputStream()
		var serial: Long? = null
		var position = start
		while (packets.size < count) {
			val header = input.readStructure(position, PAGE_HEADER_SIZE.toLong())
			if (!header.startsWith(CAPTURE_PATTERN)) damaged("No Ogg page at $position")
			val pageSerial = ByteCursor(header, SERIAL_OFFSET).u32LittleEndian()
			val segmentCount = header[SEGMENT_COUNT_OFFSET].toInt() and 0xFF
			val lacing = input.readStructure(position + PAGE_HEADER_SIZE, segmentCount.toLong()).map { it.toInt() and 0xFF }
			val bodyStart = position + PAGE_HEADER_SIZE + segmentCount
			val bodySize = lacing.sum()
			position = bodyStart + bodySize
			if (serial == null) serial = pageSerial
			if (pageSerial != serial) continue

			val body = input.readStructure(bodyStart, bodySize.toLong())
			var offset = 0
			for (value in lacing) {
				if (packet.size() + value > MAX_STRUCTURE_BYTES) damaged("Ogg packet over $MAX_STRUCTURE_BYTES bytes")
				packet.write(body, offset, value)
				offset += value
				if (value < FULL_SEGMENT) {
					packets += packet.toByteArray()
					packet.reset()
					if (packets.size == count) break
				}
			}
		}
		return packets
	}
}
