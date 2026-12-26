package com.github.dezzk.monjaro_music.cards.library

import android.widget.TextView
import com.github.dezzk.monjaro_music.cards.R

/**
 * Turns a pill with an icon and a label into a round icon button, for a library too narrow for the
 * labels. The label moves to the content description.
 */
fun TextView.showIconOnly() {
	val icon = compoundDrawablesRelative.first() ?: return
	val side = resources.getDimensionPixelSize(R.dimen.pillHeight)
	val inset = (side - icon.intrinsicWidth) / 2
	contentDescription = text
	text = null
	compoundDrawablePadding = 0
	setPaddingRelative(inset, paddingTop, inset, paddingBottom)
	layoutParams = layoutParams.apply { width = side }
}
