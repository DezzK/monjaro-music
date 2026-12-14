package com.github.dezzk.monjaro_music.app

import android.content.Context
import com.github.dezzk.monjaro_music.R
import com.github.dezzk.monjaro_music.core.ext.formatDuration
import com.github.dezzk.monjaro_music.data.files.Chapter
import com.github.dezzk.monjaro_music.data.files.FileMetadata
import com.github.dezzk.monjaro_music.data.files.TrackMetadata
import java.io.File

/** How tracks and chapters are named on screen, the same in every card. */
object TrackLabels {

	// A chapter may have no title in the file; then only its number is shown.

	/** "Перевал", or "Глава 3". */
	fun chapterTitle(chapter: Chapter, context: Context): String =
		chapter.title.ifBlank { context.getString(R.string.chapterNumbered, chapter.index + 1) }

	/** "Глава 4 · Озеро", or "Глава 4". */
	fun chapterWithNumber(chapter: Chapter, context: Context): String =
		if (chapter.title.isBlank()) context.getString(R.string.chapterNumbered, chapter.index + 1)
		else context.getString(R.string.chapterNext, chapter.index + 1, chapter.title)

	/** "Глава 3 из 12 · Перевал", or "Глава 3 из 12". */
	fun chapterOfCount(chapter: Chapter, count: Int, context: Context): String =
		if (chapter.title.isBlank()) context.getString(R.string.chapterOf, chapter.index + 1, count)
		else context.getString(R.string.chapterOfTitled, chapter.index + 1, count, chapter.title)

	/** The tag title, or the file name while the tags are unknown. */
	fun title(path: String, metadata: TrackMetadata?): String = metadata?.title ?: File(path).nameWithoutExtension

	/** The title from the tag cache if it is there, else the file name: never reads the file. */
	fun quickTitle(path: String): String = title(path, FileMetadata.getCachedMetadata(File(path)))

	fun duration(metadata: TrackMetadata?): String =
		metadata?.duration?.takeIf { it > 0 }?.let { formatDuration(it) } ?: ""

	fun trackCount(count: Int, context: Context): String =
		context.resources.getQuantityString(R.plurals.trackCount, count, count)

	fun folderCount(count: Int, context: Context): String =
		context.resources.getQuantityString(R.plurals.folderCount, count, count)

	/** "2 папки · 5 треков"; a kind with none is left out. */
	fun contents(folders: Int, tracks: Int, context: Context): String = joined(listOf(
		if (folders > 0) folderCount(folders, context) else "",
		if (tracks > 0) trackCount(tracks, context) else "",
	))

	fun joined(parts: List<String>): String = parts.filter { it.isNotEmpty() }.joinToString(SEPARATOR)

	private const val SEPARATOR = " · "
}
