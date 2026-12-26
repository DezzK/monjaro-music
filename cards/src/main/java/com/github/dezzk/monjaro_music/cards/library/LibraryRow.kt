package com.github.dezzk.monjaro_music.cards.library

/** One line of the library list, whatever it shows: a folder, a track, a queued track or a chapter. */
data class LibraryRow(
	/** A file path, or a chapter's start time for chapters. */
	val key: String,
	val title: String,
	val subtitle: String = "",
	val trailingText: String = "",
	val leading: Leading,
	val number: String = "",
	val trailing: Trailing = Trailing.NONE,
	/** The row's tinted background: the playing track, or a selected one. */
	val highlighted: Boolean = false,
	/** Accent-colored title: this is what plays. */
	val accent: Boolean = false,
	/** Already played in the queue or the book. */
	val muted: Boolean = false,
	/** A folder that holds the playing track. */
	val playingHere: Boolean = false,
) {
	enum class Leading { FOLDER, NOTE, PLAYING, NUMBER, CHECK_ON, CHECK_OFF }
	enum class Trailing { NONE, CHEVRON, REMOVE }
}
