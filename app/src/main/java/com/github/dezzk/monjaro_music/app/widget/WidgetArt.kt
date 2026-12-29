package com.github.dezzk.monjaro_music.app.widget

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** The pictures a launcher cannot draw by itself: round, darkened and blurred covers, buttons with shadows. In pixels. */
class WidgetArt(private val density: Float) {

	/** [cover] cropped to fill the area, with round corners. */
	fun rounded(cover: Bitmap, width: Int, height: Int, radius: Float): Bitmap =
		picture(width, height) { canvas -> canvas.drawCropped(cover, width, height, radius) }

	/** The cover behind a whole widget, darker toward the texts: from [scrimHeight] above the lower edge. */
	fun full(cover: Bitmap, width: Int, height: Int, radius: Float, scrim: Int, scrimHeight: Float): Bitmap = background(width, height) { canvas ->
		canvas.drawCropped(cover, width, height, radius)
		val top = height - scrimHeight
		canvas.drawRect(0F, top, width.toFloat(), height.toFloat(), Paint().apply {
			shader = LinearGradient(0F, top, 0F, height.toFloat(), SCRIM_ALPHAS.map(scrim::withAlpha).toIntArray(), SCRIM_STOPS, Shader.TileMode.CLAMP)
			xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP) // only where the cover is, the corners stay round
		})
	}

	/** The cover out of focus and under [dim]. */
	fun blurred(cover: Bitmap, width: Int, height: Int, radius: Float, dim: Int): Bitmap {
		// Blurred small: it is quick, and nothing sharp is left to lose.
		val step = BLUR_SCALE * density
		val small = canvas((width / step).toInt(), (height / step).toInt()) { it.drawCropped(cover, it.width, it.height, 0F) }
		val pixels = IntArray(small.width * small.height)
		small.getPixels(pixels, 0, small.width, 0, 0, small.width, small.height)
		small.setPixels(Blur.box(pixels, small.width, small.height, BLUR_RADIUS), 0, small.width, 0, 0, small.width, small.height)
		Canvas(small).drawColor(dim)
		return background(width, height) { it.drawCropped(small, width, height, radius) }
	}

	/** The radio's frequency in the cover's place: over its band, or with room to spare beside it. */
	fun tile(width: Int, height: Int, radius: Float, ground: Int, color: Int, frequency: String, band: String): Bitmap = picture(width, height) { canvas ->
		canvas.drawRoundRect(0F, 0F, width.toFloat(), height.toFloat(), radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = ground })
		val side = height.toFloat()
		val wide = width > side * 1.3F
		val large = textPaint(side * (if (wide) 0.36F else 0.3F), color, MEDIUM)
		val small = textPaint(max(14F * density, side * (if (wide) 0.17F else 0.13F)), color, Typeface.DEFAULT)
		if (wide) {
			large.textAlign = Paint.Align.LEFT
			small.textAlign = Paint.Align.LEFT
			canvas.drawText(frequency, side * 0.15F, large.baseline(side / 2), large)
			canvas.drawText(band, side * 0.21F + large.measureText(frequency), small.baseline(side / 2), small)
			return@picture
		}
		// A frequency like "1629" or a small tile: never wider than the tile.
		large.textSize *= min(1F, width * 0.86F / large.measureText(frequency))
		val lines = large.textSize * 1.1F + small.textSize * 1.2F
		val top = (side - lines) / 2
		canvas.drawText(frequency, width / 2F, large.baseline(top + large.textSize * 0.55F), large)
		canvas.drawText(band, width / 2F, small.baseline(top + lines - small.textSize * 0.6F), small)
	}

	/** A round button: an [icon] of [iconSide] on [ground]. */
	fun button(side: Int, ground: Int, shadow: Int, iconSide: Int, icon: Drawable): Bitmap = button(side, ground, shadow) { canvas ->
		val from = (side - iconSide) / 2
		icon.setBounds(from, from, from + iconSide, from + iconSide)
		icon.draw(canvas)
	}

	/** A round button with a short [label], such as "−60". */
	fun button(side: Int, ground: Int, shadow: Int, color: Int, label: String): Bitmap = button(side, ground, shadow) { canvas ->
		val paint = textPaint(side * 0.32F, color, MEDIUM)
		canvas.drawText(label, side / 2F, paint.baseline(side / 2F), paint)
	}

	private fun button(side: Int, ground: Int, shadow: Int, draw: (Canvas) -> Unit): Bitmap {
		val sign = canvas(side, side, draw)
		return picture(side, side) { canvas ->
			val center = side / 2F
			canvas.drawCircle(center, center, center, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ground })
			if (shadow ushr 24 != 0) {
				val blur = Paint().apply { maskFilter = BlurMaskFilter(SHADOW_BLUR * density, BlurMaskFilter.Blur.NORMAL) }
				val offset = IntArray(2)
				val outline = sign.extractAlpha(blur, offset)
				canvas.drawBitmap(outline, offset[0].toFloat(), offset[1] + density, Paint().apply { color = shadow })
			}
			canvas.drawBitmap(sign, 0F, 0F, null)
		}
	}

	private fun textPaint(size: Float, color: Int, face: Typeface) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
		textSize = size
		typeface = face
		textAlign = Paint.Align.CENTER
		this.color = color
	}

	/** Where to draw a line of digits or capitals so that its middle is at [middle]. */
	private fun Paint.baseline(middle: Float): Float = middle + textSize * CAP_HEIGHT / 2

	private fun Canvas.drawCropped(cover: Bitmap, width: Int, height: Int, radius: Float) {
		val scale = max(width.toFloat() / cover.width, height.toFloat() / cover.height)
		val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
			shader = BitmapShader(cover, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
				setLocalMatrix(Matrix().apply {
					setScale(scale, scale)
					postTranslate((width - cover.width * scale) / 2, (height - cover.height * scale) / 2)
				})
			}
		}
		drawRoundRect(RectF(0F, 0F, width.toFloat(), height.toFloat()), radius, radius, paint)
	}

	/** Drawn at a smaller size for a very large widget: the system limits the memory one may take. */
	private fun background(width: Int, height: Int, draw: (Canvas) -> Unit): Bitmap {
		val scale = min(1F, sqrt(MAX_BACKGROUND_PIXELS / (width.toFloat() * height)))
		return picture((width * scale).toInt(), (height * scale).toInt()) { canvas ->
			canvas.scale(scale, scale)
			draw(canvas)
		}
	}

	/** The system shares a bitmap that can no longer change with the launcher, and copies any other at every update. */
	private fun picture(width: Int, height: Int, draw: (Canvas) -> Unit): Bitmap = canvas(width, height, draw).copy(Bitmap.Config.ARGB_8888, false)

	private fun canvas(width: Int, height: Int, draw: (Canvas) -> Unit): Bitmap =
		Bitmap.createBitmap(max(1, width), max(1, height), Bitmap.Config.ARGB_8888).also { draw(Canvas(it)) }

	private companion object {
		val MEDIUM: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
		/** Roboto's capitals and digits, as a share of the text size. */
		const val CAP_HEIGHT = 0.711F

		val SCRIM_ALPHAS = floatArrayOf(0F, 0.72F, 0.88F).toList()
		val SCRIM_STOPS = floatArrayOf(0F, 0.45F, 1F)

		const val BLUR_SCALE = 8
		const val BLUR_RADIUS = 4
		const val SHADOW_BLUR = 2F

		/** A million pixels are 4 MB, about half of what the head unit lets a widget have. */
		const val MAX_BACKGROUND_PIXELS = 1_000_000F
	}
}

/** Three passes of a box blur, which together look like a Gaussian one. */
object Blur {

	private const val PASSES = 3

	fun box(pixels: IntArray, width: Int, height: Int, radius: Int): IntArray {
		var from = pixels.copyOf()
		var to = IntArray(pixels.size)
		repeat(PASSES) {
			for (y in 0 until height) line(from, to, y * width, 1, width, radius)
			from = to.also { to = from }
			for (x in 0 until width) line(from, to, x, width, height, radius)
			from = to.also { to = from }
		}
		return from
	}

	// Averages a window that slides along one row or column; past the ends the last pixel goes on.
	private fun line(from: IntArray, to: IntArray, start: Int, step: Int, count: Int, radius: Int) {
		fun at(i: Int) = from[start + i.coerceIn(0, count - 1) * step]
		var red = 0
		var green = 0
		var blue = 0
		fun add(pixel: Int, sign: Int) {
			red += sign * (pixel shr 16 and 0xFF)
			green += sign * (pixel shr 8 and 0xFF)
			blue += sign * (pixel and 0xFF)
		}
		for (i in -radius..radius) add(at(i), 1)
		val window = radius * 2 + 1
		for (i in 0 until count) {
			to[start + i * step] = (0xFF shl 24) or (red / window shl 16) or (green / window shl 8) or (blue / window)
			add(at(i + radius + 1), 1)
			add(at(i - radius), -1)
		}
	}
}
