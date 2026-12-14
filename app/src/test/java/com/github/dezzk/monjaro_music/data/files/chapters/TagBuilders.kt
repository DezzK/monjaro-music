package com.github.dezzk.monjaro_music.data.files.chapters

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Builds ID3v2 tags for cases ffmpeg never writes: odd frame orders, large frames, other encodings. */
object Id3 {
	const val ISO_8859_1 = 0
	const val UTF_16_WITH_BOM = 1
	const val UTF_16BE = 2
	const val UTF_8 = 3

	private const val FLAG_EXTENDED_HEADER = 0x40
	private const val CTOC_TOP_LEVEL = 0x02
	private const val NO_OFFSET = -1
	private val TERMINATOR = byteArrayOf(0)

	fun tag(version: Int, vararg frames: ByteArray, extendedHeader: ByteArray? = null): ByteArray {
		val flags = if (extendedHeader != null) FLAG_EXTENDED_HEADER else 0
		val body = (extendedHeader ?: ByteArray(0)) + concat(*frames)
		return "ID3".latin1() + byteArrayOf(version.toByte(), 0, flags.toByte()) + syncsafe(body.size) + body
	}

	fun frame(version: Int, id: String, body: ByteArray): ByteArray {
		val size = if (version == 4) syncsafe(body.size) else int(body.size)
		return id.latin1() + size + byteArrayOf(0, 0) + body
	}

	fun chapter(version: Int, id: String, startMs: Int, vararg subFrames: ByteArray): ByteArray {
		val times = int(startMs) + int(startMs + 1) + int(NO_OFFSET) + int(NO_OFFSET)
		return frame(version, "CHAP", id.latin1() + TERMINATOR + times + concat(*subFrames))
	}

	fun tableOfContents(version: Int, id: String, topLevel: Boolean, vararg children: String): ByteArray {
		val flags = if (topLevel) CTOC_TOP_LEVEL else 0
		val entries = concat(*children.map { it.latin1() + TERMINATOR }.toTypedArray())
		return frame(version, "CTOC", id.latin1() + TERMINATOR + byteArrayOf(flags.toByte(), children.size.toByte()) + entries)
	}

	/** A TIT2 frame; [text] is already encoded and terminated as [encoding] wants. */
	fun title(version: Int, encoding: Int, text: ByteArray): ByteArray =
		frame(version, "TIT2", byteArrayOf(encoding.toByte()) + text)

	fun syncsafe(value: Int): ByteArray = ByteArray(4) { ((value shr (7 * (3 - it))) and 0x7F).toByte() }

	fun int(value: Int): ByteArray = ByteBuffer.allocate(Int.SIZE_BYTES).putInt(value).array()
}

/** Builds a Vorbis comment block: vendor string, comment count, then length-prefixed comments. */
fun vorbisComments(vararg comments: String): ByteArray {
	val out = ByteArrayOutputStream()
	fun length(value: Int) = out.write(ByteBuffer.allocate(Int.SIZE_BYTES).order(ByteOrder.LITTLE_ENDIAN).putInt(value).array())
	fun string(value: String) = value.toByteArray().let { length(it.size); out.write(it) }
	string("test vendor")
	length(comments.size)
	comments.forEach(::string)
	return out.toByteArray()
}

fun concat(vararg parts: ByteArray): ByteArray = parts.fold(ByteArray(0)) { all, part -> all + part }
