package com.github.dezzk.monjaro_music.app.main

import android.app.Activity
import android.view.Display
import android.view.View
import androidx.core.view.updatePadding
import com.github.dezzk.monjaro_music.R

/** Adjusts the padding of [content], which fills the window of [activity], to the head unit's panels around it. */
fun fitSystemPanels(content: View, activity: Activity) {
	@Suppress("DEPRECATION")
	val displayId = activity.windowManager.defaultDisplay.displayId
	if (displayId == Display.DEFAULT_DISPLAY) {
		// The status bar is above the window there and has enough room under its icons.
		content.updatePadding(top = 0)
	} else {
		// On the passenger screen the system panel sits on the right and covers the window's edge.
		content.updatePadding(right = content.paddingRight + content.resources.getDimensionPixelSize(R.dimen.passengerPanelOverlap))
	}
}
