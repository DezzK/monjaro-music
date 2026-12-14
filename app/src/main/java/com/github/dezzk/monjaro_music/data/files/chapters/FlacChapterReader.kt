package com.github.dezzk.monjaro_music.data.files.chapters

import java.io.RandomAccessFile

/** Chapters in the VORBIS_COMMENT metadata block of a FLAC file. Other blocks, pictures included, are skipped. */
internal object FlacChapterReader {
	private val MAGIC = "fLaC".asciiBytes()
	private const val BLOCK_HEADER_SIZE = 4
	private const val LAST_BLOCK_FLAG = 0x80
	private const val BLOCK_TYPE_MASK = 0x7F
	private const val BLOCK_TYPE_VORBIS_COMMENT = 4

	fun matches(head: ByteArray): Boolean = head.startsWith(MAGIC)

	fun read(input: RandomAccessFile, start: Long): List<ParsedChapter> {
		var position = start + MAGIC.size
		while (true) {
			val header = ByteCursor(input.readStructure(position, BLOCK_HEADER_SIZE.toLong()))
			val flags = header.u8()
			// The rest of the header is a 24-bit length.
			val length = (header.u8().toLong() shl Short.SIZE_BITS) or header.u16().toLong()
			val bodyStart = position + BLOCK_HEADER_SIZE
			if (flags and BLOCK_TYPE_MASK == BLOCK_TYPE_VORBIS_COMMENT) {
				return VorbisCommentChapters.read(ByteCursor(input.readStructure(bodyStart, length)))
			}
			if (flags and LAST_BLOCK_FLAG != 0) return emptyList()
			position = bodyStart + length
		}
	}
}
