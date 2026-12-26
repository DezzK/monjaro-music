package com.github.dezzk.monjaro_music.cards.player

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.github.dezzk.monjaro_music.cards.R

/** The whole book as a thin bar cut into chapters, filled up to the current position. */
class ChapterProgressView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

	private var lengths: List<Long> = emptyList()
	private var position = 0L

	private val gap = resources.getDimension(R.dimen.bookProgressGap)
	private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ContextCompat.getColor(context, R.color.seekTrack) }
	private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ContextCompat.getColor(context, R.color.textSecondary) }
	private val segment = RectF()

	fun setChapters(chapterLengths: List<Long>) {
		lengths = chapterLengths
		invalidate()
	}

	fun setPosition(positionMillis: Long) {
		position = positionMillis
		invalidate()
	}

	override fun onDraw(canvas: Canvas) {
		val total = lengths.sum()
		if (total <= 0L) return

		val available = width - gap * (lengths.size - 1)
		val radius = height / 2F
		var x = 0F
		var start = 0L

		for (length in lengths) {
			val w = available * length / total
			segment.set(x, 0F, x + w, height.toFloat())
			canvas.drawRoundRect(segment, radius, radius, trackPaint)

			val filled = ((position - start).toFloat() / length).coerceIn(0F, 1F)
			if (filled > 0F) {
				canvas.save()
				canvas.clipRect(x, 0F, x + w * filled, height.toFloat())
				canvas.drawRoundRect(segment, radius, radius, fillPaint)
				canvas.restore()
			}

			x += w + gap
			start += length
		}
	}
}
