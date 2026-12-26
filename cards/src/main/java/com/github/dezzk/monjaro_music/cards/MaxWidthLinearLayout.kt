package com.github.dezzk.monjaro_music.cards

import android.content.Context
import android.util.AttributeSet
import android.widget.LinearLayout

/** A LinearLayout that takes the width it is offered, up to `android:maxWidth`. */
class MaxWidthLinearLayout @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : LinearLayout(context, attrs) {

	private val maxWidth: Int

	init {
		val values = context.obtainStyledAttributes(attrs, intArrayOf(android.R.attr.maxWidth))
		maxWidth = values.getDimensionPixelSize(0, Int.MAX_VALUE)
		values.recycle()
	}

	override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
		val mode = MeasureSpec.getMode(widthMeasureSpec)
		val capped = if (mode != MeasureSpec.UNSPECIFIED && MeasureSpec.getSize(widthMeasureSpec) > maxWidth) {
			MeasureSpec.makeMeasureSpec(maxWidth, mode)
		} else widthMeasureSpec
		super.onMeasure(capped, heightMeasureSpec)
	}
}
