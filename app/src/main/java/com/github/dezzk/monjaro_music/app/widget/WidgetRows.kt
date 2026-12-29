package com.github.dezzk.monjaro_music.app.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.TypedValue
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import androidx.annotation.LayoutRes
import com.github.dezzk.monjaro_music.R
import com.github.dezzk.monjaro_music.app.MusicApp

/** The rows of a widget's list with the look they have there. Equal ones need not be drawn again. */
data class WidgetRows(val list: WidgetList, val style: Style) {

	/** Sizes in pixels. */
	data class Style(
		@LayoutRes val root: Int,
		val height: Int,
		val font: Float,
		val smallFont: Float,
		val text: Int,
		val textSecondary: Int,
		val highlight: Int,
	)

	/** The row of the widget [id], or of a picture without one. */
	fun views(position: Int, id: Int?, context: Context): RemoteViews {
		val row = list.row(position, context)
		return blank(context).apply {
			setTextViewText(R.id.widgetRowName, row.name)
			setTextViewText(R.id.widgetRowSide, row.side)
			setTextColor(R.id.widgetRowName, style.text)
			setTextColor(R.id.widgetRowSide, style.textSecondary)
			setTextViewTextSize(R.id.widgetRowName, TypedValue.COMPLEX_UNIT_PX, style.font)
			setTextViewTextSize(R.id.widgetRowSide, TypedValue.COMPLEX_UNIT_PX, style.smallFont)
			tint(R.id.widgetRowGround, if (row.current) style.highlight else 0)
			if (id != null && row.command != null) setOnClickFillInIntent(R.id.widgetRow, WidgetIntents.forRow(id, row.command))
		}
	}

	/** Stands in for a row while it is being read. */
	fun blank(context: Context) = RemoteViews(context.packageName, style.root).apply {
		setInt(R.id.widgetRowName, "setHeight", style.height)
		tint(R.id.widgetRowGround, 0)
	}
}

/** Gives the launcher the rows of a widget's list, one by one as they scroll into view. */
class WidgetRowsService : RemoteViewsService() {

	override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
		Rows(intent.data?.authority?.toIntOrNull() ?: 0, applicationContext)

	/** The launcher calls it on its own threads and takes the time it needs for a row. */
	private class Rows(private val id: Int, private val context: Context) : RemoteViewsFactory {

		@Volatile
		private var rows: WidgetRows? = null

		override fun onCreate() = Unit
		override fun onDestroy() = Unit

		override fun onDataSetChanged() {
			rows = MusicApp.of(context).widgets.rows(id)
		}

		override fun getCount(): Int = rows?.list?.size ?: 0

		override fun getViewAt(position: Int): RemoteViews? {
			val rows = rows ?: return null
			// The list may have become shorter while the launcher was asking.
			return if (position < rows.list.size) rows.views(position, id, context) else rows.blank(context)
		}

		override fun getLoadingView(): RemoteViews? = rows?.blank(context)
		override fun getViewTypeCount(): Int = ROW_LAYOUTS
		override fun getItemId(position: Int): Long = position.toLong()
		override fun hasStableIds(): Boolean = false
	}

	companion object {
		/** One for each shadow, see [WidgetPalette.Shadow]. */
		private const val ROW_LAYOUTS = 3

		/** The launcher keeps the list as it is while the address stays the same. */
		fun intent(id: Int, context: Context): Intent =
			Intent(context, WidgetRowsService::class.java).setData(Uri.Builder().scheme("widget").authority(id.toString()).build())
	}
}
