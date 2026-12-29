package com.github.dezzk.monjaro_music.app.widget

import android.content.Context
import android.util.AttributeSet
import android.view.ViewGroup
import kotlin.math.max

/** Puts its children in rows, `android:spacing` apart, and begins a new row when one is full. */
class FlowLayout @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : ViewGroup(context, attrs) {

	private val spacing: Int

	init {
		val values = context.obtainStyledAttributes(attrs, intArrayOf(android.R.attr.spacing))
		spacing = values.getDimensionPixelSize(0, 0)
		values.recycle()
	}

	override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
		measureChildren(widthMeasureSpec, heightMeasureSpec)
		val width = MeasureSpec.getSize(widthMeasureSpec)
		setMeasuredDimension(width, resolveSize(flow(width) { _, _, _ -> }, heightMeasureSpec))
	}

	override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
		flow(right - left) { child, x, y -> getChildAt(child).run { layout(x, y, x + measuredWidth, y + measuredHeight) } }
	}

	/** Tells [place] where every child goes, and returns the height they take. */
	private fun flow(width: Int, place: (Int, Int, Int) -> Unit): Int {
		var x = 0
		var y = 0
		var rowHeight = 0
		for (i in 0 until childCount) {
			val child = getChildAt(i)
			if (x > 0 && x + child.measuredWidth > width) {
				x = 0
				y += rowHeight + spacing
				rowHeight = 0
			}
			place(i, x, y)
			x += child.measuredWidth + spacing
			rowHeight = max(rowHeight, child.measuredHeight)
		}
		return y + rowHeight
	}
}
