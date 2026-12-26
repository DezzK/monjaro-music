package com.github.dezzk.monjaro_music.cards.radio

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import androidx.annotation.ColorRes
import androidx.annotation.DimenRes
import androidx.core.content.ContextCompat
import com.github.dezzk.monjaro_music.api.RadioBand
import com.github.dezzk.monjaro_music.cards.R

/**
 * The band drawn as a tuning scale: ticks with labels, a dot over each favorite, a pointer at the
 * tuned frequency and, while the tuner seeks or scans, a shade over the stretch it has covered.
 * It only shows; the radio is tuned with the buttons under it.
 */
class TuningScaleView(context: Context, attrs: AttributeSet?) : View(context, attrs) {

	/** Where the scale puts its ticks and labels, in the band's frequency ids. */
	private class Marks(val from: Int, val to: Int, val step: Int, val majorEvery: Int, val labels: IntProgression)

	private var band = RadioBand.FM
	private var frequency: Int? = null
	private var favorites: List<Int> = emptyList()
	private var sweepFrom: Int? = null

	private val minorTick = fill(R.color.seekTrack)
	private val majorTick = fill(R.color.iconInactive)
	private val pointer = fill(R.color.primary)
	private val favoriteDot = fill(R.color.iconInactive)
	private val sweep = fill(R.color.primarySoft)
	private val label = fill(R.color.textSecondary).apply {
		textAlign = Paint.Align.CENTER
		textSize = themeDimension(R.attr.radioCaptionSize)
		fontFeatureSettings = "tnum"
	}
	private val rect = RectF()

	/** [sweepFrom] is where a running seek or scan started; null draws no shade. */
	fun show(band: RadioBand, frequency: Int?, favorites: List<Int>, sweepFrom: Int?) {
		this.band = band
		this.frequency = frequency
		this.favorites = favorites
		this.sweepFrom = sweepFrom
		invalidate()
	}

	override fun onDraw(canvas: Canvas) {
		val tuned = frequency
		val from = sweepFrom
		if (from != null && tuned != null) {
			val top = dp(R.dimen.tuningScaleSweepTop)
			rect.set(minOf(x(from), x(tuned)), top, maxOf(x(from), x(tuned)), top + dp(R.dimen.tuningScaleSweepHeight))
			val radius = dp(R.dimen.tuningScaleSweepRadius)
			canvas.drawRoundRect(rect, radius, radius, sweep)
		}

		val dotRadius = dp(R.dimen.tuningScaleDot) / 2
		for (favorite in favorites) {
			canvas.drawCircle(x(favorite), dotRadius, dotRadius, if (favorite == tuned) pointer else favoriteDot)
		}

		val marks = MARKS.getValue(band)
		val tickWidth = dp(R.dimen.tuningScaleTickWidth)
		val ticksBottom = dp(R.dimen.tuningScaleTicksBottom)
		for (mark in marks.from..marks.to step marks.step) {
			val major = mark % marks.majorEvery == 0
			val height = dp(if (major) R.dimen.tuningScaleMajorTick else R.dimen.tuningScaleMinorTick)
			drawBar(canvas, x(mark), ticksBottom - height, ticksBottom, tickWidth, if (major) majorTick else minorTick)
		}

		if (tuned != null) {
			val top = dp(R.dimen.tuningScalePointerTop)
			drawBar(canvas, x(tuned), top, top + dp(R.dimen.tuningScalePointerHeight), dp(R.dimen.tuningScalePointerWidth), pointer)
		}

		// Labels center on a line under the ticks; the outer ones may reach into the card's padding.
		val metrics = label.fontMetrics
		val baseline = dp(R.dimen.tuningScaleLabelCenter) - (metrics.ascent + metrics.descent) / 2
		for (mark in marks.labels) {
			canvas.drawText(band.formatWhole(mark), x(mark), baseline, label)
		}
	}

	private fun drawBar(canvas: Canvas, centerX: Float, top: Float, bottom: Float, width: Float, paint: Paint) {
		rect.set(centerX - width / 2, top, centerX + width / 2, bottom)
		canvas.drawRoundRect(rect, width / 2, width / 2, paint)
	}

	private fun x(frequency: Int): Float = band.fraction(frequency) * width

	private fun dp(@DimenRes id: Int): Float = resources.getDimension(id)

	private fun fill(@ColorRes id: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ContextCompat.getColor(context, id) }

	private fun themeDimension(attr: Int): Float {
		val value = TypedValue()
		context.theme.resolveAttribute(attr, value, true)
		return value.getDimension(resources.displayMetrics)
	}

	private companion object {
		// FM: a tick every 0.5 MHz, a long one every 2 MHz, labels every 4 MHz. AM: a tick every
		// 25 kHz, a long one every 100 kHz, labels every 200 kHz.
		val MARKS = mapOf(
			RadioBand.FM to Marks(8800, RadioBand.FM.max, 50, 200, 8800..RadioBand.FM.max step 400),
			RadioBand.AM to Marks(550, 1625, 25, 100, 600..1600 step 200),
		)
	}
}
