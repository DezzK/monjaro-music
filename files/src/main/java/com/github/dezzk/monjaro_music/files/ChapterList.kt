package com.github.dezzk.monjaro_music.files

import com.github.dezzk.monjaro_music.api.Chapter
import com.github.dezzk.monjaro_music.files.chapters.ParsedChapter
import org.json.JSONArray
import org.json.JSONObject

/** Makes a track's chapters from what its file holds, and writes them for the tag cache. */
object ChapterList {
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
