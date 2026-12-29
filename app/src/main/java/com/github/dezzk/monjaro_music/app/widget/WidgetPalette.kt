package com.github.dezzk.monjaro_music.app.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import androidx.annotation.ColorRes
import androidx.core.content.ContextCompat
import com.github.dezzk.monjaro_music.R
import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Accent
import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Ink
import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Theme
import com.github.dezzk.monjaro_music.cards.R as CardsR

/** The colors of one widget: the car's day or night ones, or white or black over a picture. */
class WidgetPalette private constructor(
	val card: Int,
	val text: Int,
	val textSecondary: Int,
	val icon: Int,
	/** The part of the progress bar that is still to play. */
	val track: Int,
	val fill: Int,
	val accent: Int,
	val onAccent: Int,
	/** Behind the row that is on now, and behind an active button without a background. */
	val highlight: Int,
	/** Behind the radio's frequency. */
	val tile: Int,
	val shadow: Shadow,
) {
	/** Keeps the texts and icons readable right on the wallpaper. */
	enum class Shadow(val color: Int) { NONE(Color.TRANSPARENT), DARK(0xCC000000.toInt()), LIGHT(0xCCFFFFFF.toInt()) }

	/** What stands behind the texts. */
	enum class Ground { CARD, PICTURE, WALLPAPER }

	companion object {
		fun of(settings: WidgetSettings, ground: Ground, carNight: Boolean, cover: Bitmap?, context: Context): WidgetPalette {
			val night = when (settings.theme) {
				Theme.CAR -> carNight
				Theme.LIGHT -> false
				Theme.DARK -> true
			}
			// The colors under white texts are the night ones, whatever the time of day.
			val dark = when (ground) {
				Ground.CARD -> night
				Ground.PICTURE -> true
				Ground.WALLPAPER -> settings.ink == Ink.WHITE
			}
			val colors = Colors(context, dark)
			val card = colors[CardsR.color.card]
			val accent = accent(settings.accent, card, cover, colors)
			val onAccent = colors[CardsR.color.onPrimary]
			if (ground == Ground.CARD) {
				val seeThrough = settings.opacity < SEE_THROUGH_BELOW
				return WidgetPalette(
					card = card,
					text = colors[CardsR.color.textPrimary],
					textSecondary = colors[if (seeThrough) R.color.widgetTextSecondaryStrong else R.color.widgetTextSecondary],
					icon = colors[R.color.widgetIcon],
					track = colors[CardsR.color.seekTrack],
					fill = accent,
					accent = accent,
					onAccent = onAccent,
					highlight = colors[CardsR.color.rowHighlight],
					tile = colors[R.color.widgetTile],
					shadow = Shadow.NONE,
				)
			}

			val ink = colors[if (dark) R.color.widgetInkWhite else R.color.widgetInkBlack]
			return WidgetPalette(
				card = card,
				text = ink,
				textSecondary = ink.withAlpha(0.82F),
				icon = ink,
				track = ink.withAlpha(if (dark) 0.32F else 0.28F),
				fill = if (ground == Ground.WALLPAPER) ink else accent,
				accent = accent,
				onAccent = onAccent,
				highlight = ink.withAlpha(if (dark) 0.24F else 0.12F),
				tile = colors[if (dark) R.color.widgetScrim else R.color.widgetInkWhite].withAlpha(0.72F),
				shadow = when {
					ground != Ground.WALLPAPER -> Shadow.NONE
					dark -> Shadow.DARK
					else -> Shadow.LIGHT
				},
			)
		}

		private fun accent(accent: Accent, card: Int, cover: Bitmap?, colors: Colors): Int = when (accent) {
			Accent.BLUE -> colors[CardsR.color.primary]
			Accent.TEAL -> colors[R.color.widgetTeal]
			Accent.AMBER -> colors[R.color.widgetAmber]
			Accent.PINK -> colors[R.color.widgetPink]
			Accent.PLAIN -> colors[CardsR.color.textPrimary]
			// The radio, a missing cover and a gray one have no color to lend.
			Accent.COVER -> cover?.let { CoverColor.of(it.sample()) }?.let { Color.BLACK or CoverColor.readable(it, card) } ?: colors[CardsR.color.primary]
		}

		/** An accent as the settings screen offers it, in the colors the car has on now. The cover's own is shown with a cover. */
		fun swatch(accent: Accent, context: Context): Int =
			Colors(context, context.resources.configuration.isNight).let { accent(accent, it[CardsR.color.card], null, it) }

		private fun Bitmap.sample(): IntArray {
			val small = Bitmap.createScaledBitmap(this, SAMPLE_SIDE, SAMPLE_SIDE, true)
			return IntArray(SAMPLE_SIDE * SAMPLE_SIDE).also { small.getPixels(it, 0, SAMPLE_SIDE, 0, 0, SAMPLE_SIDE, SAMPLE_SIDE) }
		}

		private const val SAMPLE_SIDE = 32
		/** A card this thin, in percent, lets so much of the wallpaper through that the second line needs more contrast. */
		private const val SEE_THROUGH_BELOW = 80
	}

	/** The app's day or night colors, whichever the car has on now. */
	private class Colors(context: Context, night: Boolean) {
		private val context = context.createConfigurationContext(Configuration(context.resources.configuration).apply {
			uiMode = uiMode and Configuration.UI_MODE_NIGHT_MASK.inv() or if (night) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
		})

		operator fun get(@ColorRes color: Int): Int = ContextCompat.getColor(context, color)
	}
}

val Configuration.isNight: Boolean get() = uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

fun Int.withAlpha(alpha: Float): Int = this and 0xFFFFFF or (Math.round(alpha * 255) shl 24)
