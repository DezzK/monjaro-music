package com.github.dezzk.monjaro_music.cards

import android.content.res.Configuration
import androidx.annotation.StyleRes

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
	FULL,

	/**
	 * A part of a screen that other things share: the player at full size, and the list beside it
	 * while it is open. The app around makes the room, see [MusicScreen]; no window's width leads here.
	 */
	EXPANDING;

	/** One card at a time. */
	val oneCard: Boolean get() = this == NARROW

	/** The library and the station list stay closed until they are asked for. */
	val listOnDemand: Boolean get() = this == NARROW || this == EXPANDING

	/** The sizes of the player and radio cards. The theme the cards are inflated with must have them. */
	@get:StyleRes
	val playerSizes: Int get() = if (this == WIDE) R.style.ThemeOverlay_Player_Compact else R.style.ThemeOverlay_Player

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
