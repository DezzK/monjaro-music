package com.github.dezzk.monjaro_music.data.files.chapters

import java.io.RandomAccessFile
import java.nio.charset.Charset

/**
 * CHAP and CTOC frames of an ID3v2.3 or v2.4 tag (the ID3v2 Chapter Frame Addendum), as found in
 * MP3 and raw AAC files. Frames are walked with seeks, so a large cover picture is never loaded.
 */
internal object Id3ChapterReader {
	private val MAGIC = "ID3".asciiBytes()
	private const val HEADER_SIZE = 10
	private const val FOOTER_SIZE = 10
	private const val FRAME_HEADER_SIZE = 10
	private const val V23 = 3
	private const val V24 = 4
	private val SUPPORTED_VERSIONS = V23..V24
	private const val VERSION_OFFSET = 3
	private const val FLAGS_OFFSET = 5
	private const val SIZE_OFFSET = 6

	private const val TAG_FLAG_UNSYNCHRONISATION = 0x80
	private const val TAG_FLAG_EXTENDED_HEADER = 0x40
	private const val TAG_FLAG_FOOTER = 0x10

	private val CHAP = fourCC("CHAP")
	private val CTOC = fourCC("CTOC")
	private val TIT2 = fourCC("TIT2")

	/** Start, end, start offset and end offset: four 32-bit fields after a CHAP element id. */
	private const val CHAP_TIMES_SIZE = 16
	private const val CTOC_FLAG_TOP_LEVEL = 0x02

	private const val ENCODING_ISO_8859_1 = 0
	private const val ENCODING_UTF_16_WITH_BOM = 1
	private const val ENCODING_UTF_16BE = 2
	private const val ENCODING_UTF_8 = 3

	private const val SYNCSAFE_BITS_PER_BYTE = 7
	private const val SYNCSAFE_BYTE_MASK = (1L shl SYNCSAFE_BITS_PER_BYTE) - 1

	fun matches(head: ByteArray): Boolean = head.startsWith(MAGIC)

	/** Where the tag starting at [start] ends, which is where the audio (or another container) begins. */
	fun tagEnd(input: RandomAccessFile, start: Long): Long = Header.read(input, start).tagEnd

	fun read(input: RandomAccessFile, start: Long): List<ParsedChapter> {
		val header = Header.read(input, start)
		// v2.2 has three-letter frame ids and predates CHAP.
		if (header.version !in SUPPORTED_VERSIONS) return emptyList()
		// Undoing tag-wide unsynchronisation would mean loading the whole tag; such tags are rare.
		if (header.flags and TAG_FLAG_UNSYNCHRONISATION != 0) return emptyList()

		val chapters = LinkedHashMap<String, ParsedChapter>()
		val tables = LinkedHashMap<String, TableOfContents>()
		val fileFrames = frames(header.version, header.framesStart(input), header.framesEnd) { position, length ->
			input.readStructure(position, length.toLong())
		}
		for (frame in fileFrames) {
			when (frame.id) {
				CHAP -> frame.body()?.let { chapter(it, header.version) }?.let { (id, chapter) -> chapters[id] = chapter }
				CTOC -> frame.body()?.let { tableOfContents(it) }?.let { tables[it.id] = it }
			}
		}

		val topLevel = tables.values.firstOrNull { it.isTopLevel }
		val listed = topLevel?.let { inTableOrder(it, chapters, tables) }.orEmpty()
		return listed.ifEmpty { chapters.values.toList().sortedByStart() }
	}

	private class Header(val version: Int, val flags: Int, private val start: Long, tagSize: Long) {
		val framesEnd = start + HEADER_SIZE + tagSize
		val tagEnd = framesEnd + if (flags and TAG_FLAG_FOOTER != 0) FOOTER_SIZE else 0

		fun framesStart(input: RandomAccessFile): Long {
			val afterHeader = start + HEADER_SIZE
			if (flags and TAG_FLAG_EXTENDED_HEADER == 0) return afterHeader
			val size = ByteCursor(input.readStructure(afterHeader, Int.SIZE_BYTES.toLong())).u32()
			// v2.4 counts the size field itself and stores it syncsafe; v2.3 does neither.
			return if (version == V24) afterHeader + syncsafe(size) else afterHeader + Int.SIZE_BYTES + size
		}

		companion object {
			fun read(input: RandomAccessFile, start: Long): Header {
				val bytes = input.readStructure(start, HEADER_SIZE.toLong())
				val version = bytes[VERSION_OFFSET].toInt() and 0xFF
				val flags = bytes[FLAGS_OFFSET].toInt() and 0xFF
				return Header(version, flags, start, syncsafe(ByteCursor(bytes, SIZE_OFFSET).u32()))
			}
		}
	}

	private class Frame(val id: Int, private val version: Int, private val flags: Int, private val load: () -> ByteArray) {
		/** The frame's content, or null when it is compressed, encrypted or unsynchronised. */
		fun body(): ByteArray? {
			var skip = 0
			if (version == V24) {
				if (flags and (V24_COMPRESSED or V24_ENCRYPTED or V24_UNSYNCHRONISED) != 0) return null
				if (flags and V24_GROUPED != 0) skip += GROUP_ID_SIZE
				if (flags and V24_DATA_LENGTH != 0) skip += Int.SIZE_BYTES
			} else {
				if (flags and (V23_COMPRESSED or V23_ENCRYPTED) != 0) return null
				if (flags and V23_GROUPED != 0) skip += GROUP_ID_SIZE
			}
			val bytes = load()
			return if (skip > bytes.size) null else bytes.copyOfRange(skip, bytes.size)
		}

		companion object {
			// Second flag byte of a frame header.
			private const val V23_COMPRESSED = 0x80
			private const val V23_ENCRYPTED = 0x40
			private const val V23_GROUPED = 0x20
			private const val V24_GROUPED = 0x40
			private const val V24_COMPRESSED = 0x08
			private const val V24_ENCRYPTED = 0x04
			private const val V24_UNSYNCHRONISED = 0x02
			private const val V24_DATA_LENGTH = 0x01
			private const val GROUP_ID_SIZE = 1
		}
	}

	/**
	 * Frames between [start] and [end], up to the padding. The same walk serves the tag in the file and
	 * the sub-frames inside a CHAP frame; [read] fetches bytes from whichever of the two it is.
	 */
	private fun frames(version: Int, start: Long, end: Long, read: (position: Long, length: Int) -> ByteArray) = sequence {
		var position = start
		while (position + FRAME_HEADER_SIZE <= end) {
			val headerBytes = read(position, FRAME_HEADER_SIZE)
			// Padding is zeros and no frame id starts with one. Stopping here spares walking a large
			// padding area ten bytes at a time.
			if (headerBytes[0] == 0.toByte()) break
			val header = ByteCursor(headerBytes)
			val id = header.u32().toInt()
			val rawSize = header.u32()
			val size = if (version == V24) syncsafe(rawSize) else rawSize
			val flags = header.u16() and 0xFF
			val bodyStart = position + FRAME_HEADER_SIZE
			if (bodyStart + size > end) damaged("ID3 frame at $position runs past the tag")
			yield(Frame(id, version, flags) { read(bodyStart, size.toInt()) })
			position = bodyStart + size
		}
	}

	private fun chapter(body: ByteArray, version: Int): Pair<String, ParsedChapter> {
		val cursor = ByteCursor(body)
		val id = cursor.elementId()
		val startMs = cursor.u32()
		cursor.skip(CHAP_TIMES_SIZE - Int.SIZE_BYTES)
		val subFrames = frames(version, cursor.position.toLong(), body.size.toLong()) { position, length ->
			body.copyOfRange(position.toInt(), position.toInt() + length)
		}
		val title = subFrames.firstOrNull { it.id == TIT2 }?.body()?.let { text(it) }.orEmpty()
		return id to ParsedChapter(startMs, title)
	}

	/** CHAP and CTOC frames name themselves and each other with zero-terminated ISO-8859-1 ids. */
	private fun ByteCursor.elementId(): String = String(untilZero(), Charsets.ISO_8859_1)

	private class TableOfContents(val id: String, val isTopLevel: Boolean, val children: List<String>)

	private fun tableOfContents(body: ByteArray): TableOfContents {
		val cursor = ByteCursor(body)
		val id = cursor.elementId()
		val flags = cursor.u8()
		val children = List(cursor.u8()) { cursor.elementId() }
		return TableOfContents(id, flags and CTOC_FLAG_TOP_LEVEL != 0, children)
	}

	/** Chapters as [table] lists them, descending into nested tables; [seen] guards against loops. */
	private fun inTableOrder(
		table: TableOfContents,
		chapters: Map<String, ParsedChapter>,
		tables: Map<String, TableOfContents>,
		seen: MutableSet<String> = mutableSetOf(),
	): List<ParsedChapter> {
		if (!seen.add(table.id)) return emptyList()
		return table.children.flatMap { child ->
			chapters[child]?.let { listOf(it) }
				?: tables[child]?.let { inTableOrder(it, chapters, tables, seen) }
				?: emptyList()
		}
	}

	/** A text frame's first string; the frame starts with a byte naming its encoding. */
	private fun text(body: ByteArray): String {
		if (body.isEmpty()) return ""
		val charset: Charset
		val unitSize: Int
		when (body[0].toInt()) {
			ENCODING_ISO_8859_1 -> { charset = Charsets.ISO_8859_1; unitSize = 1 }
			ENCODING_UTF_16_WITH_BOM -> { charset = Charsets.UTF_16; unitSize = 2 }
			ENCODING_UTF_16BE -> { charset = Charsets.UTF_16BE; unitSize = 2 }
			ENCODING_UTF_8 -> { charset = Charsets.UTF_8; unitSize = 1 }
			else -> return ""
		}
		var end = 1
		while (end + unitSize <= body.size && (0 until unitSize).any { body[end + it] != 0.toByte() }) end += unitSize
		return String(body, 1, end - 1, charset)
	}

	/** Syncsafe integers keep the top bit of every byte clear, leaving 7 bits per byte. */
	private fun syncsafe(value: Long): Long = (0 until Int.SIZE_BYTES).fold(0L) { result, i ->
		val byte = (value ushr (Byte.SIZE_BITS * i)) and SYNCSAFE_BYTE_MASK
		result or (byte shl (SYNCSAFE_BITS_PER_BYTE * i))
	}
}
