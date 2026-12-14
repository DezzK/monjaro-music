package com.github.dezzk.monjaro_music.data.files.chapters

import java.io.EOFException
import java.io.IOException
import java.io.RandomAccessFile

/**
 * The most a reader pulls into memory for one structure (a tag, a box, a packet). Chapter data is
 * tiny, so anything bigger is cover art or a broken size field and is not worth the allocation.
 */
internal const val MAX_STRUCTURE_BYTES = 16 * 1024 * 1024

/** Thrown when a file's structure makes no sense; [ChapterReader] turns it into "no chapters". */
internal class DamagedFileException(message: String) : IOException(message)

internal fun damaged(message: String): Nothing = throw DamagedFileException(message)

/** Packs a four-character code (an MP4 box type, an ID3 frame id) into an Int for cheap comparison. */
internal fun fourCC(code: String): Int {
	require(code.length == 4) { "Not a four-character code: $code" }
	return code.fold(0) { packed, char -> (packed shl 8) or (char.code and 0xFF) }
}

/** The bytes of a magic string such as `OggS`, which is plain ASCII. */
internal fun String.asciiBytes(): ByteArray = toByteArray(Charsets.US_ASCII)

internal fun ByteArray.startsWith(prefix: ByteArray): Boolean =
	size >= prefix.size && prefix.indices.all { this[it] == prefix[it] }

/** Reads [length] bytes at [position], refusing anything past the end of the file or over the size cap. */
internal fun RandomAccessFile.readStructure(position: Long, length: Long): ByteArray {
	if (length < 0 || length > MAX_STRUCTURE_BYTES) damaged("Structure of $length bytes at $position")
	if (position < 0 || position + length > length()) throw EOFException("$length bytes at $position run past the end")
	seek(position)
	return ByteArray(length.toInt()).also { readFully(it) }
}

/** Sequential reader over an in-memory structure; running off the end means the structure is damaged. */
internal class ByteCursor(private val bytes: ByteArray, start: Int = 0) {
	var position = start
		private set

	val remaining: Int
		get() = bytes.size - position

	fun u8(): Int = bytes[advance(1)].toInt() and 0xFF

	fun u16(): Int = (u8() shl 8) or u8()

	fun u32(): Long = (u16().toLong() shl 16) or u16().toLong()

	fun u64(): Long = (u32() shl 32) or u32()

	fun u32LittleEndian(): Long {
		val at = advance(4)
		return (0 until 4).fold(0L) { value, i -> value or ((bytes[at + i].toLong() and 0xFF) shl (8 * i)) }
	}

	fun bytes(count: Int): ByteArray {
		val at = advance(count)
		return bytes.copyOfRange(at, at + count)
	}

	fun skip(count: Int) {
		advance(count)
	}

	/** Bytes up to the next zero byte, which is consumed but not returned. */
	fun untilZero(): ByteArray {
		var end = position
		while (end < bytes.size && bytes[end] != 0.toByte()) end++
		if (end == bytes.size) damaged("Unterminated string at $position")
		return bytes(end - position).also { skip(1) }
	}

	private fun advance(count: Int): Int {
		if (count < 0 || count > remaining) damaged("Need $count bytes at $position, have $remaining")
		return position.also { position += count }
	}
}
