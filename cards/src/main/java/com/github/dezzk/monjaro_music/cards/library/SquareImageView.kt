package com.github.dezzk.monjaro_music.cards.library

import android.content.Context
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatImageView
import kotlin.math.min

/** An image as wide as it is tall: the large cover fills the card's height. */
class SquareImageView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : AppCompatImageView(context, attrs) {

	override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
		super.onMeasure(widthMeasureSpec, heightMeasureSpec)
		// Beside the details the cover is as tall as the card; stacked above them it must fit the width too.
		val side = if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.EXACTLY) min(measuredWidth, measuredHeight) else measuredHeight
		setMeasuredDimension(side, side)
	}
}
