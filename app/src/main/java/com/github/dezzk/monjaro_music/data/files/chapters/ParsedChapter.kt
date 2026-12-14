package com.github.dezzk.monjaro_music.data.files.chapters

/** A chapter as the file's header describes it. [title] is empty when the file gives none. */
data class ParsedChapter(val startMs: Long, val title: String)

internal const val MS_PER_SECOND = 1000L

/** Stable, so chapters that share a start keep the order the file listed them in. */
internal fun List<ParsedChapter>.sortedByStart(): List<ParsedChapter> = sortedBy { it.startMs }
