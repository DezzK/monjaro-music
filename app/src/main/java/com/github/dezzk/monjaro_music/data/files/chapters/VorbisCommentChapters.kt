package com.github.dezzk.monjaro_music.data.files.chapters

/**
 * Chapters written as Vorbis comments (the Xiph chapter extension), shared by Ogg Opus, Ogg Vorbis
 * and FLAC: `CHAPTER001=00:01:02.500` gives the start and `CHAPTER001NAME=...` the title.
 */
internal object VorbisCommentChapters {
	/** Keys are case-insensitive and the number may have any number of digits. */
	private val KEY = Regex("CHAPTER(\\d+)(NAME)?", RegexOption.IGNORE_CASE)
	private val TIME = Regex("(\\d+):(\\d+):(\\d+)(?:\\.(\\d+))?")
	private const val MILLISECOND_DIGITS = 3
	private const val SECONDS_PER_MINUTE = 60L
	private const val MINUTES_PER_HOUR = 60L

	/** Reads a comment block (vendor string, then the comments) starting at [cursor]'s position. */
	fun read(cursor: ByteCursor): List<ParsedChapter> {
		cursor.skip(cursor.u32LittleEndian().toInt())
		val count = cursor.u32LittleEndian()
		val starts = sortedMapOf<Int, Long>()
		val names = mutableMapOf<Int, String>()
		for (i in 0 until count) {
			val comment = String(cursor.bytes(cursor.u32LittleEndian().toInt()), Charsets.UTF_8)
			val separator = comment.indexOf('=')
			if (separator < 0) continue
			val key = KEY.matchEntire(comment.substring(0, separator)) ?: continue
			val number = key.groupValues[1].toIntOrNull() ?: continue
			val value = comment.substring(separator + 1)
			if (key.groupValues[2].isEmpty()) {
				parseTime(value)?.let { starts[number] = it }
			} else {
				names[number] = value
			}
		}
		return starts.map { (number, start) -> ParsedChapter(start, names[number].orEmpty()) }.sortedByStart()
	}

	/** `HH:MM:SS` with an optional fraction of any length; hours may exceed two digits. */
	private fun parseTime(value: String): Long? {
		val match = TIME.matchEntire(value.trim()) ?: return null
		val (hours, minutes, seconds) = match.groupValues.subList(1, 4).map { it.toLongOrNull() ?: return null }
		val totalSeconds = (hours * MINUTES_PER_HOUR + minutes) * SECONDS_PER_MINUTE + seconds
		val fraction = match.groupValues[4]
		val milliseconds = fraction.take(MILLISECOND_DIGITS).padEnd(MILLISECOND_DIGITS, '0').toLong()
		return totalSeconds * MS_PER_SECOND + milliseconds
	}
}
