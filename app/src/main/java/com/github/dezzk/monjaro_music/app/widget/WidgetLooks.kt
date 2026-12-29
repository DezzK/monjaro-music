package com.github.dezzk.monjaro_music.app.widget

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.github.dezzk.monjaro_music.R
import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Look

/** How the settings screens name and draw the looks. */

@get:StringRes
val Look.label: Int get() = when (this) {
	Look.AUTO -> R.string.widgetLookAuto
	Look.STRIP -> R.string.widgetStrip
	Look.CARD -> R.string.widgetCard
	Look.SQUARE -> R.string.widgetSquare
	Look.TALL -> R.string.widgetTall
	Look.LIST -> R.string.widgetList
}

@get:DrawableRes
val Look.icon: Int get() = when (this) {
	Look.AUTO -> R.drawable.ic_look_auto
	Look.STRIP -> R.drawable.ic_look_strip
	Look.CARD -> R.drawable.ic_look_card
	Look.SQUARE -> R.drawable.ic_look_square
	Look.TALL -> R.drawable.ic_look_tall
	Look.LIST -> R.drawable.ic_look_list
}

/** A size to try this look at: [size] itself if it suits the look. */
fun Look.trySize(size: WidgetSize): WidgetSize = if (this == Look.AUTO || WidgetLayout.lookFor(size) == this) size else when (this) {
	Look.AUTO -> size
	Look.STRIP -> WidgetSize(620, 96)
	Look.CARD -> WidgetSize(620, 200)
	Look.SQUARE -> WidgetSize(320, 320)
	Look.TALL -> WidgetSize(320, 520)
	Look.LIST -> WidgetSize(880, 410)
}

fun WidgetSize.label(context: Context): String = context.getString(R.string.widgetSize, width, height)
