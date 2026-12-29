package com.github.dezzk.monjaro_music.app.widget

import java.io.Serializable

/** How one placed widget looks and behaves. The defaults are what a new widget starts with. */
data class WidgetSettings(
	val look: Look = Look.AUTO,
	/** The size of the texts and buttons, in percent. */
	val scale: Int = 100,
	/** The rounding of the corners, in dp. */
	val radius: Int = 20,
	val background: Background = Background.CARD,
	/** How much of the wallpaper the background covers, in percent. */
	val opacity: Int = 100,
	val theme: Theme = Theme.CAR,
	/** The color of everything on a widget without a background. */
	val ink: Ink = Ink.WHITE,
	val accent: Accent = Accent.BLUE,
	val cover: Boolean = true,
	val artist: Boolean = true,
	val next: Boolean = true,
	val progress: Progress = Progress.TIME,
	val extras: Set<Extra> = setOf(Extra.MODES, Extra.FAVORITE, Extra.SOURCE),
	val source: Source = Source.ANY,
	val tap: Tap = Tap.PLAYER,
	val idle: Idle = Idle.LAST_TRACK,
) : Serializable {
	/** Where the parts stand, see [WidgetLayout]. */
	enum class Look {
		/** The one that suits the widget's size. */
		AUTO, STRIP, CARD, SQUARE, TALL, LIST,
	}

	enum class Background { CARD, COVER, NONE }

	enum class Theme { CAR, LIGHT, DARK }

	enum class Ink { WHITE, BLACK }

	enum class Accent { BLUE, TEAL, AMBER, PINK, PLAIN, COVER }

	enum class Progress { NONE, LINE, TIME }

	/** The buttons beside play, previous and next. They take the free room in this order. */
	enum class Extra { MODES, SKIP, VOLUME, FAVORITE, SOURCE }

	/** What the widget follows. */
	enum class Source { ANY, MUSIC, RADIO }

	/** What a tap outside the buttons opens. */
	enum class Tap { PLAYER, LIBRARY, NOTHING }

	/** What the widget does while nothing plays. */
	enum class Idle { LAST_TRACK, HIDE }

	companion object {
		// The values the settings screen steps through.
		val SCALES = 80..140 step 10
		val RADII = 0..40 step 4
		val OPACITIES = 30..100 step 10
	}
}
