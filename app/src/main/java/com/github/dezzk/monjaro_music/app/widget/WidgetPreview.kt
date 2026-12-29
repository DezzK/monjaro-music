package com.github.dezzk.monjaro_music.app.widget

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import androidx.core.content.ContextCompat
import com.github.dezzk.monjaro_music.R
import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Background
import com.github.dezzk.monjaro_music.databinding.WidgetPreviewBinding
import kotlin.math.max
import kotlin.math.min

/**
 * The widget being set up, in a dashed frame with a handle that makes it larger or smaller. That only
 * tries a size out: on the home screen the launcher decides.
 */
@SuppressLint("ClickableViewAccessibility") // the handle is there to drag, not to click
class WidgetPreview @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : FrameLayout(context, attrs) {

	var onResize: (WidgetSize) -> Unit = {}

	private val binding = WidgetPreviewBinding.inflate(LayoutInflater.from(context), this)
	private val density = resources.displayMetrics.density
	private val outline = GradientDrawable().apply {
		setStroke(px(FRAME_WIDTH), ContextCompat.getColor(context, R.color.widgetPreviewFrame), FRAME_DASH * density, FRAME_DASH * density)
	}

	private var shown: WidgetPicture.Subject? = null
	private var grabbed: Grab? = null

	/** Where the handle was taken, on the screen: the handle itself moves with the widget. */
	private class Grab(val x: Float, val y: Float, val size: WidgetSize, val scale: Float)

	init {
		binding.previewFrame.background = outline
		binding.previewHandle.setOnTouchListener { _, event -> onDrag(event) }
	}

	fun show(subject: WidgetPicture.Subject) {
		shown = subject
		binding.previewPicture.show(subject)
		requestLayout()
	}

	override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
		super.onLayout(changed, left, top, right, bottom)
		val subject = shown ?: return
		val picture = binding.previewPicture
		val scale = picture.scaleOf(subject.size)
		val radius = if (subject.settings.background == Background.NONE) 0 else subject.settings.radius
		outline.cornerRadius = (radius * scale + FRAME_GAP) * density

		val halfWidth = Math.round(subject.size.width * scale * density / 2)
		val halfHeight = Math.round(subject.size.height * scale * density / 2)
		val middleX = (picture.left + picture.right) / 2
		val middleY = (picture.top + picture.bottom) / 2
		val gap = px(FRAME_GAP)
		binding.previewFrame.placeAt(middleX - halfWidth - gap, middleY - halfHeight - gap, middleX + halfWidth + gap, middleY + halfHeight + gap)

		val handle = binding.previewHandle
		val x = min(middleX + halfWidth + px(HANDLE_OUTSIDE), width) - handle.measuredWidth
		val y = min(middleY + halfHeight + px(HANDLE_OUTSIDE), height) - handle.measuredHeight
		handle.layout(x, y, x + handle.measuredWidth, y + handle.measuredHeight)
	}

	private fun View.placeAt(left: Int, top: Int, right: Int, bottom: Int) {
		measure(MeasureSpec.makeMeasureSpec(right - left, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(bottom - top, MeasureSpec.EXACTLY))
		layout(left, top, right, bottom)
	}

	private fun onDrag(event: MotionEvent): Boolean {
		val size = shown?.size ?: return false
		when (event.actionMasked) {
			MotionEvent.ACTION_DOWN -> grabbed = Grab(event.rawX, event.rawY, size, binding.previewPicture.scaleOf(size))
			MotionEvent.ACTION_MOVE -> grabbed?.let { from ->
				// The widget stays in the middle, so it grows on both sides.
				val growth = 2 / (from.scale * density)
				val resized = WidgetSize(
					snapped(from.size.width + (event.rawX - from.x) * growth, WIDTHS, from.size.width),
					snapped(from.size.height + (event.rawY - from.y) * growth, HEIGHTS, from.size.height),
				)
				if (resized != size) onResize(resized)
			}
			MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> grabbed = null
		}
		return true
	}

	/** A widget the launcher has made larger than [range] may stay as large as it was. */
	private fun snapped(value: Float, range: IntRange, before: Int): Int =
		(Math.round(value / SIZE_STEP) * SIZE_STEP).coerceIn(range.first, max(range.last, before))

	private fun px(dp: Int): Int = Math.round(dp * density)

	private companion object {
		val WIDTHS = 100..880
		val HEIGHTS = 70..540
		const val SIZE_STEP = 10

		const val FRAME_WIDTH = 2
		const val FRAME_DASH = 6F
		const val FRAME_GAP = 6
		/** How far the handle stands out of the widget's corner, while there is room for it. */
		const val HANDLE_OUTSIDE = 34
	}
}
