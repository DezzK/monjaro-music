package com.github.dezzk.monjaro_music.data.files

import com.github.dezzk.monjaro_music.data.Const
import com.github.dezzk.monjaro_music.data.files.chapters.ParsedChapter
import org.json.JSONArray
import org.json.JSONObject

/** One chapter of a track: where it starts and what the file calls it (may be empty). */
data class Chapter(val index: Int, val startTime: Long, val title: String) {

	companion object {
		private const val KEY_START = "s"
		private const val KEY_TITLE = "t"

		/**
		 * The file's chapters sorted by start (an ID3 table of contents may list them in any order)
		 * and, when the track's length is known, without the ones that start past its end.
		 */
		fun from(parsed: List<ParsedChapter>, trackDuration: Long): List<Chapter> =
			parsed.filter { trackDuration <= 0L || it.startMs < trackDuration }
				.sortedBy { it.startMs }
				.mapIndexed { i, chapter -> Chapter(i, chapter.startMs, chapter.title.trim()) }

		fun serialize(chapters: List<Chapter>): String {
			val array = JSONArray()
			chapters.forEach { array.put(JSONObject().put(KEY_START, it.startTime).put(KEY_TITLE, it.title)) }
			return array.toString()
		}

		fun deserialize(s: String?): List<Chapter> {
			if (s.isNullOrBlank()) return emptyList()
			return try {
				val array = JSONArray(s)
				(0 until array.length()).map {
					val o = array.getJSONObject(it)
					Chapter(it, o.getLong(KEY_START), o.optString(KEY_TITLE))
				}
			} catch (_: Exception) {
				emptyList()
			}
		}
	}
}

// The lists below are sorted by start time.

/** The chapter playing at [position]. */
fun List<Chapter>.indexAt(position: Long): Int = indexOfLast { it.startTime <= position }.coerceAtLeast(0)

/** Where chapter [index] ends: the next one's start, or the end of the track. */
fun List<Chapter>.endOf(index: Int, trackDuration: Long): Long = getOrNull(index + 1)?.startTime ?: trackDuration

fun List<Chapter>.nextAfter(position: Long): Chapter? = firstOrNull { it.startTime > position }

/** "Previous" goes to the start of the current chapter unless it began less than [Const.PREV_THRESHOLD] ago. */
fun List<Chapter>.previousFor(position: Long): Chapter? = lastOrNull { it.startTime < position - Const.PREV_THRESHOLD }
