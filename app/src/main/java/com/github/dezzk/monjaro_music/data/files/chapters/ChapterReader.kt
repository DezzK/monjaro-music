package com.github.dezzk.monjaro_music.data.files.chapters

import java.io.File
import java.io.RandomAccessFile

/**
 * Reads chapter marks from audio file headers without decoding anything, because Android's
 * MediaMetadataRetriever cannot list chapters. The container is recognized by its magic bytes:
 * ID3v2 (MP3, raw AAC), MP4 (m4a, m4b), Ogg (Opus, Vorbis) and FLAC. WAV, MIDI and anything else
 * have no chapters.
 */
object ChapterReader {
	/** Enough bytes for every magic below; MP4 needs the most, a box size and then `ftyp`. */
	private const val SNIFF_SIZE = 8

	/** MP4 files whose first box is not `ftyp` (some older QuickTime writers) are still worth a look. */
	private val MP4_EXTENSIONS = setOf("m4a", "m4b")

	/**
	 * Chapters of [file] in playback order: sorted by start, except that an ID3 table of contents
	 * (CTOC) wins when there is one. Empty when the format has none, is unsupported, or the file is
	 * damaged. Never throws.
	 */
	fun read(file: File): List<ParsedChapter> = try {
		RandomAccessFile(file, "r").use { read(it, file.extension.lowercase()) }
	} catch (e: Exception) {
		// A damaged or unreadable file plays without chapters rather than failing the caller.
		emptyList()
	}

	private fun read(input: RandomAccessFile, extension: String): List<ParsedChapter> {
		var start = 0L
		var head = sniff(input, start)
		if (Id3ChapterReader.matches(head)) {
			Id3ChapterReader.read(input, start).let { if (it.isNotEmpty()) return it }
			// Some taggers put an ID3 tag in front of other containers, FLAC most often.
			start = Id3ChapterReader.tagEnd(input, start)
			head = sniff(input, start)
		}
		return when {
			FlacChapterReader.matches(head) -> FlacChapterReader.read(input, start)
			OggChapterReader.matches(head) -> OggChapterReader.read(input, start)
			Mp4ChapterReader.matches(head) || extension in MP4_EXTENSIONS -> Mp4ChapterReader.read(input, start)
			else -> emptyList()
		}
	}

	/** The first bytes at [start], fewer when the file is shorter. */
	private fun sniff(input: RandomAccessFile, start: Long): ByteArray =
		input.readStructure(start, minOf(SNIFF_SIZE.toLong(), input.length() - start).coerceAtLeast(0))
}
