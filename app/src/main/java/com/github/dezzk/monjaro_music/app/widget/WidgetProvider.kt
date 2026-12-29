package com.github.dezzk.monjaro_music.app.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle
import com.github.dezzk.monjaro_music.app.MusicApp

/**
 * What the system says about the placed widgets; [Widgets] does the work. There is only one widget,
 * offered in the launcher's list three times with a different size to start from.
 */
abstract class WidgetProvider : AppWidgetProvider() {

	override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = widgets(context).redraw(ids)

	override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) = widgets(context).refresh()

	override fun onDeleted(context: Context, ids: IntArray) = widgets(context).onDeleted(ids)

	override fun onRestored(context: Context, before: IntArray, after: IntArray) = widgets(context).onRestored(before, after)

	private fun widgets(context: Context): Widgets = MusicApp.of(context).widgets

	companion object {
		val ALL = listOf(StripWidget::class.java, CardWidget::class.java, SquareWidget::class.java)
	}
}

class StripWidget : WidgetProvider()
class CardWidget : WidgetProvider()
class SquareWidget : WidgetProvider()
