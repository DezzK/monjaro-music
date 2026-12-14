package com.github.dezzk.monjaro_music.app.main

import android.content.res.Configuration

/**
 * How the screen is laid out for the window the app has. Full screen is 1770 or 1920 dp wide,
 * depending on the system panel. The Monjaro split gives one app about a third of that
 * (620–670 dp) and the other the rest (1140–1240 dp).
 */
enum class WindowLayout {
	/** The narrow part of a split: one card at a time, the player or the library with a mini player. */
	NARROW,

	/** The wide part of a split: both cards, the player squeezed so the list keeps its width. */
	WIDE,

	/** The whole screen: both cards at full size. */
	FULL;

	/** One card at a time. */
	val oneCard: Boolean get() = this == NARROW

	/** The player drops to its compact sizes. */
	val compactPlayer: Boolean get() = this == WIDE

	/** The library is too narrow for labeled action buttons and side-by-side settings. */
	val compactLibrary: Boolean get() = this != FULL

	companion object {
		private const val WIDE_MIN_DP = 900
		private const val FULL_MIN_DP = 1400

		fun of(configuration: Configuration): WindowLayout = forWidth(configuration.screenWidthDp)

		fun forWidth(widthDp: Int): WindowLayout = when {
			widthDp >= FULL_MIN_DP -> FULL
			widthDp >= WIDE_MIN_DP -> WIDE
			else -> NARROW
		}
	}
}
