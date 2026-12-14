package com.github.dezzk.monjaro_music.data.files.chapters

import java.io.RandomAccessFile

/**
 * Chapters of an MP4 file (m4a, m4b): the Nero `chpl` box when there is one, otherwise the
 * QuickTime chapter track, which is all that Apple's audiobooks carry. Boxes are walked with seeks,
 * so the audio and its sample tables (megabytes in a long book) are never loaded.
 */
internal object Mp4ChapterReader {
	private val FTYP = fourCC("ftyp")
	private val MOOV = fourCC("moov")
	private val UDTA = fourCC("udta")
	private val CHPL = fourCC("chpl")
	private val TRAK = fourCC("trak")
	private val TKHD = fourCC("tkhd")
	private val TREF = fourCC("tref")
	private val CHAP = fourCC("chap")
	private val MDIA = fourCC("mdia")
	private val MDHD = fourCC("mdhd")
	private val MINF = fourCC("minf")
	private val STBL = fourCC("stbl")
	private val STTS = fourCC("stts")
	private val STSC = fourCC("stsc")
	private val STSZ = fourCC("stsz")
	private val STCO = fourCC("stco")
	private val CO64 = fourCC("co64")

	private const val BOX_HEADER_SIZE = 8
	private const val BOX_TYPE_OFFSET = 4
	private const val LARGE_SIZE_FIELD = Long.SIZE_BYTES
	/** Box size 1: the real size follows the type as a 64-bit field. */
	private const val SIZE_IS_LARGE = 1L
	/** Box size 0: the box runs to the end of its parent, or of the file at the top level. */
	private const val SIZE_TO_END = 0L

	/** A full box opens with a version byte and then three bytes of flags. */
	private const val FULL_BOX_FLAGS_SIZE = 3
	/** Creation and modification times in a version 0 tkhd or mdhd; version 1 makes them 64-bit. */
	private const val TIMES_SIZE_V0 = 8
	private const val TIMES_SIZE_V1 = 16
	private const val VERSION_WITH_64_BIT_TIMES = 1

	/** chpl start times count 100-nanosecond units. */
	private const val NERO_UNITS_PER_MS = 10_000L
	/** Far more chapters than any book has; keeps a bogus sample count from allocating gigabytes. */
	private const val MAX_CHAPTER_SAMPLES = 10_000L

	private val UTF_16_BIG_ENDIAN_BOM = byteArrayOf(0xFE.toByte(), 0xFF.toByte())
	private val UTF_16_LITTLE_ENDIAN_BOM = byteArrayOf(0xFF.toByte(), 0xFE.toByte())

	fun matches(head: ByteArray): Boolean =
		head.size >= BOX_HEADER_SIZE && ByteCursor(head, BOX_TYPE_OFFSET).u32().toInt() == FTYP

	fun read(input: RandomAccessFile, start: Long): List<ParsedChapter> {
		val moov = input.boxes(start, input.length()).firstOrNull { it.type == MOOV } ?: return emptyList()
		val nero = input.child(moov, UDTA)?.let { input.child(it, CHPL) }?.let { neroChapters(input, it) }.orEmpty()
		return nero.ifEmpty { chapterTrack(input, moov) }
	}

	private class Box(val type: Int, val bodyStart: Long, val end: Long) {
		val bodySize: Long
			get() = end - bodyStart
	}

	/** Boxes laid end to end in [start, end), read lazily so a search stops at the first match. */
	private fun RandomAccessFile.boxes(start: Long, end: Long) = sequence {
		var position = start
		while (position + BOX_HEADER_SIZE <= end) {
			val header = ByteCursor(readStructure(position, BOX_HEADER_SIZE.toLong()))
			var size = header.u32()
			val type = header.u32().toInt()
			var headerSize = BOX_HEADER_SIZE.toLong()
			when (size) {
				SIZE_IS_LARGE -> {
					size = ByteCursor(readStructure(position + headerSize, LARGE_SIZE_FIELD.toLong())).u64()
					headerSize += LARGE_SIZE_FIELD
				}
				SIZE_TO_END -> size = end - position
			}
			if (size < headerSize || size > end - position) damaged("Box at $position has size $size")
			yield(Box(type, position + headerSize, position + size))
			position += size
		}
	}

	private fun RandomAccessFile.children(parent: Box) = boxes(parent.bodyStart, parent.end)

	private fun RandomAccessFile.child(parent: Box, type: Int): Box? = children(parent).firstOrNull { it.type == type }

	private fun RandomAccessFile.descend(parent: Box, vararg path: Int): Box? =
		path.fold(parent as Box?) { box, type -> box?.let { child(it, type) } }

	private fun RandomAccessFile.body(box: Box): ByteCursor = ByteCursor(readStructure(box.bodyStart, box.bodySize))

	/** Reads a full box's version and steps over its flags. */
	private fun ByteCursor.fullBoxVersion(): Int = u8().also { skip(FULL_BOX_FLAGS_SIZE) }

	private fun neroChapters(input: RandomAccessFile, chpl: Box): List<ParsedChapter> {
		val cursor = input.body(chpl)
		val version = cursor.fullBoxVersion()
		// Version 1 has four more bytes nobody documents; ffmpeg skips them too.
		if (version != 0) cursor.skip(Int.SIZE_BYTES)
		return List(cursor.u8()) {
			val start = cursor.u64()
			val title = String(cursor.bytes(cursor.u8()), Charsets.UTF_8)
			ParsedChapter(start / NERO_UNITS_PER_MS, title)
		}.sortedByStart()
	}

	/** The text track that another track names in its `tref/chap` box; each sample is one chapter. */
	private fun chapterTrack(input: RandomAccessFile, moov: Box): List<ParsedChapter> {
		val tracks = input.children(moov).filter { it.type == TRAK }.toList()
		val chapterTrackId = tracks.firstNotNullOfOrNull { track ->
			input.descend(track, TREF, CHAP)?.let { input.body(it) }?.takeIf { it.remaining >= Int.SIZE_BYTES }?.u32()
		} ?: return emptyList()
		val track = tracks.firstOrNull { trackId(input, it) == chapterTrackId } ?: return emptyList()

		val mdia = input.child(track, MDIA) ?: return emptyList()
		val timescale = input.child(mdia, MDHD)?.let { timescale(input, it) } ?: return emptyList()
		if (timescale <= 0) damaged("Chapter track timescale $timescale")
		val stbl = input.descend(mdia, MINF, STBL) ?: return emptyList()
		return samples(input, stbl)?.map { sample ->
			ParsedChapter(sample.time * MS_PER_SECOND / timescale, chapterTitle(input, sample))
		}.orEmpty()
	}

	private fun trackId(input: RandomAccessFile, track: Box): Long? {
		val cursor = input.child(track, TKHD)?.let { input.body(it) } ?: return null
		skipVersionedTimes(cursor)
		return cursor.u32()
	}

	private fun timescale(input: RandomAccessFile, mdhd: Box): Long {
		val cursor = input.body(mdhd)
		skipVersionedTimes(cursor)
		return cursor.u32()
	}

	/** tkhd and mdhd open the same way: version, flags, then creation and modification times. */
	private fun skipVersionedTimes(cursor: ByteCursor) {
		cursor.skip(if (cursor.fullBoxVersion() == VERSION_WITH_64_BIT_TIMES) TIMES_SIZE_V1 else TIMES_SIZE_V0)
	}

	private class Sample(val time: Long, val offset: Long, val size: Long)

	/** Where each sample of a track sits and when it starts, from the track's sample table. */
	private fun samples(input: RandomAccessFile, stbl: Box): List<Sample>? {
		val stts = input.child(stbl, STTS) ?: return null
		val stsc = input.child(stbl, STSC) ?: return null
		val stsz = input.child(stbl, STSZ) ?: return null
		val chunkOffsets = input.child(stbl, STCO)?.let { entries(input, it) { u32() } }
			?: input.child(stbl, CO64)?.let { entries(input, it) { u64() } }
			?: return null
		val sizes = sampleSizes(input, stsz)
		val times = sampleTimes(input, stts, sizes.size)
		val offsets = sampleOffsets(input, stsc, chunkOffsets, sizes)
		return sizes.indices.map { Sample(times[it], offsets[it], sizes[it]) }
	}

	/** The entries of a full box that holds a 32-bit entry count and then the entries. */
	private fun <T> entries(input: RandomAccessFile, box: Box, entry: ByteCursor.() -> T): List<T> {
		val cursor = input.body(box)
		cursor.fullBoxVersion()
		val count = cursor.u32()
		// No entry is shorter than four bytes, which bounds a bogus count before anything is allocated.
		if (count > cursor.remaining / Int.SIZE_BYTES) damaged("Box claims $count entries")
		return List(count.toInt()) { cursor.entry() }
	}

	private fun sampleSizes(input: RandomAccessFile, stsz: Box): List<Long> {
		val cursor = input.body(stsz)
		cursor.fullBoxVersion()
		val commonSize = cursor.u32()
		val count = cursor.u32()
		if (count > MAX_CHAPTER_SAMPLES) damaged("Chapter track claims $count samples")
		return List(count.toInt()) { if (commonSize != 0L) commonSize else cursor.u32() }
	}

	private fun sampleTimes(input: RandomAccessFile, stts: Box, sampleCount: Int): LongArray {
		val times = LongArray(sampleCount)
		var sample = 0
		var time = 0L
		for ((count, delta) in entries(input, stts) { u32() to u32() }) {
			repeat(minOf(count, (sampleCount - sample).toLong()).toInt()) {
				times[sample++] = time
				time += delta
			}
		}
		if (sample < sampleCount) damaged("stts covers $sample of $sampleCount samples")
		return times
	}

	/** A run of chunks, from [firstChunk] (counting from 1) up to the next run, that hold the same number of samples. */
	private class ChunkRun(val firstChunk: Long, val samplesPerChunk: Long)

	private fun sampleOffsets(input: RandomAccessFile, stsc: Box, chunkOffsets: List<Long>, sizes: List<Long>): LongArray {
		// Each entry ends with a sample description index, which does not matter here.
		val runs = entries(input, stsc) { ChunkRun(u32(), u32()).also { skip(Int.SIZE_BYTES) } }
		val offsets = LongArray(sizes.size)
		var sample = 0
		var run = 0
		for ((index, chunkOffset) in chunkOffsets.withIndex()) {
			if (sample == sizes.size) break
			while (run + 1 < runs.size && runs[run + 1].firstChunk <= index + 1) run++
			val samplesInChunk = runs.getOrNull(run)?.samplesPerChunk ?: 0
			var offset = chunkOffset
			repeat(minOf(samplesInChunk, (sizes.size - sample).toLong()).toInt()) {
				offsets[sample] = offset
				offset += sizes[sample++]
			}
		}
		if (sample < sizes.size) damaged("Chunks hold $sample of ${sizes.size} samples")
		return offsets
	}

	/** A text sample: a 16-bit length, then the text in UTF-8, or in UTF-16 when it opens with a BOM. */
	private fun chapterTitle(input: RandomAccessFile, sample: Sample): String {
		if (sample.size < Short.SIZE_BYTES) return ""
		val cursor = ByteCursor(input.readStructure(sample.offset, sample.size))
		val text = cursor.bytes(minOf(cursor.u16(), cursor.remaining))
		val isUtf16 = text.startsWith(UTF_16_BIG_ENDIAN_BOM) || text.startsWith(UTF_16_LITTLE_ENDIAN_BOM)
		return String(text, if (isUtf16) Charsets.UTF_16 else Charsets.UTF_8)
	}
}
