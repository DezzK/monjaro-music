package com.github.dezzk.monjaro_music.app.widget

import android.app.Activity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.github.dezzk.monjaro_music.R
import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Background
import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Ink
import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Source
import com.github.dezzk.monjaro_music.cards.TrackLabels
import com.github.dezzk.monjaro_music.cards.library.SettingsPage
import com.github.dezzk.monjaro_music.databinding.WidgetListPageBinding
import com.github.dezzk.monjaro_music.databinding.WidgetListRowBinding

/** The placed widgets in the player's settings: some launchers open a widget's settings only once, when it is added. */
class WidgetListPage(private val activity: Activity, private val widgets: Widgets) : SettingsPage {

	override val title = R.string.widgetsTitle
	override val icon = R.drawable.ic_widgets

	private var page: WidgetListPageBinding? = null

	override fun createView(parent: ViewGroup): View =
		WidgetListPageBinding.inflate(LayoutInflater.from(activity), parent, false).also { page = it }.root

	override fun onShown() = refresh()

	/** The rows may be out of date. */
	fun refresh() {
		val rows = page?.widgetRows ?: return
		rows.removeAllViews()
		for (placed in widgets.placed()) rows.addView(row(placed, rows))
	}

	private fun row(placed: Widgets.Placed, parent: ViewGroup): View {
		val row = WidgetListRowBinding.inflate(LayoutInflater.from(activity), parent, false)
		val settings = placed.settings
		val night = activity.resources.configuration.isNight
		row.widgetScene.clipToOutline = true
		row.widgetScene.setImageResource(sceneOf(night))
		// Something that plays: a widget may hide otherwise.
		val sample = if (settings.source == Source.RADIO) WidgetSample.RADIO else WidgetSample.MUSIC
		row.widgetThumbnail.show(WidgetPicture.Subject(placed.size, settings, sample, night))
		row.widgetName.setText(WidgetLayout.lookOf(settings, placed.size).label)
		row.widgetAbout.text = TrackLabels.joined(listOf(placed.size.label(activity), describe(settings)))
		row.root.setOnClickListener { activity.startActivity(WidgetSettingsActivity.intent(placed.id, activity)) }
		return row.root
	}

	private fun describe(settings: WidgetSettings): String = activity.getString(when (settings.background) {
		Background.CARD -> R.string.widgetOnCard
		Background.COVER -> R.string.widgetOnCover
		Background.NONE -> if (settings.ink == Ink.WHITE) R.string.widgetOnNothingWhite else R.string.widgetOnNothingBlack
	})
}

/** What stands behind a widget in the pictures of it, in place of the user's wallpaper. */
fun sceneOf(night: Boolean): Int = if (night) R.drawable.widget_scene_night else R.drawable.widget_scene_day
