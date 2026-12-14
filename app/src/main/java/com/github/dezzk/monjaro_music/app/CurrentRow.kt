package com.github.dezzk.monjaro_music.app

import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

/**
 * Scrolls the list so the row at [position], the one that plays, lands a third of the way down;
 * with no such row (a negative position) the list goes back to its top.
 */
fun RecyclerView.showCurrentRow(position: Int) {
	val layoutManager = layoutManager as LinearLayoutManager
	if (position < 0) layoutManager.scrollToPosition(0)
	else layoutManager.scrollToPositionWithOffset(position, height / CURRENT_ROW_OFFSET_DIVIDER)
}

private const val CURRENT_ROW_OFFSET_DIVIDER = 3
