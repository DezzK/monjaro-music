package com.github.dezzk.monjaro_music.app.widget

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** The accent a cover lends to its widget. Works on plain 0xRRGGBB numbers. */
object CoverColor {

	/** The color the cover has most of, grays left aside; null for a cover that is all gray. */
	fun of(pixels: IntArray): Int? {
		val weights = DoubleArray(HUES)
		val reds = DoubleArray(HUES)
		val greens = DoubleArray(HUES)
		val blues = DoubleArray(HUES)
		for (pixel in pixels) {
			val color = Hsl.of(pixel)
			val vividness = color.chroma
			if (vividness < MIN_CHROMA) continue
			val hue = (color.hue * HUES).toInt().coerceIn(0, HUES - 1)
			weights[hue] += vividness
			reds[hue] += vividness * (pixel shr 16 and 0xFF)
			greens[hue] += vividness * (pixel shr 8 and 0xFF)
			blues[hue] += vividness * (pixel and 0xFF)
		}
		val most = weights.indices.maxByOrNull { weights[it] } ?: return null
		val weight = weights[most]
		if (weight <= pixels.size * MIN_SHARE) return null
		return rgb(reds[most] / weight, greens[most] / weight, blues[most] / weight)
	}

	/** [color] made lighter or darker until it can be read on [ground]. */
	fun readable(color: Int, ground: Int): Int {
		val lighter = luminance(ground) < MIDDLE_LUMINANCE
		var shifted = Hsl.of(color)
		while (contrast(shifted.toRgb(), ground) < MIN_CONTRAST) {
			val lightness = shifted.lightness + if (lighter) LIGHTNESS_STEP else -LIGHTNESS_STEP
			if (lightness !in 0.0..1.0) break
			shifted = shifted.copy(lightness = lightness)
		}
		return shifted.toRgb()
	}

	/** The contrast ratio of WCAG, from 1 to 21. */
	fun contrast(one: Int, other: Int): Double {
		val a = luminance(one)
		val b = luminance(other)
		return (max(a, b) + 0.05) / (min(a, b) + 0.05)
	}

	private fun luminance(color: Int): Double {
		fun channel(shift: Int): Double {
			val value = (color shr shift and 0xFF) / 255.0
			return if (value <= 0.03928) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
		}
		return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
	}

	private fun rgb(red: Double, green: Double, blue: Double): Int {
		fun channel(value: Double) = Math.round(value).toInt().coerceIn(0, 255)
		return (channel(red) shl 16) or (channel(green) shl 8) or channel(blue)
	}

	/** Every part from 0 to 1. */
	private data class Hsl(val hue: Double, val saturation: Double, val lightness: Double) {

		val chroma: Double get() = saturation * (1 - abs(2 * lightness - 1))

		fun toRgb(): Int {
			fun channel(at: Double): Double {
				val k = (at + hue * 12) % 12
				return 255 * (lightness - saturation * min(lightness, 1 - lightness) * max(-1.0, min(min(k - 3, 9 - k), 1.0)))
			}
			return rgb(channel(0.0), channel(8.0), channel(4.0))
		}

		companion object {
			fun of(color: Int): Hsl {
				val red = (color shr 16 and 0xFF) / 255.0
				val green = (color shr 8 and 0xFF) / 255.0
				val blue = (color and 0xFF) / 255.0
				val high = max(red, max(green, blue))
				val low = min(red, min(green, blue))
				val lightness = (high + low) / 2
				val chroma = high - low
				if (chroma == 0.0) return Hsl(0.0, 0.0, lightness)
				val hue = when (high) {
					red -> (green - blue) / chroma + 6
					green -> (blue - red) / chroma + 2
					else -> (red - green) / chroma + 4
				} % 6 / 6
				return Hsl(hue, chroma / (1 - abs(2 * lightness - 1)), lightness)
			}
		}
	}

	private const val HUES = 24
	private const val MIN_CHROMA = 0.18
	/** A cover with less color than this is gray to the eye. */
	private const val MIN_SHARE = 0.01
	private const val MIN_CONTRAST = 4.5
	private const val MIDDLE_LUMINANCE = 0.18
	private const val LIGHTNESS_STEP = 0.02
}
