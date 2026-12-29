package com.github.dezzk.monjaro_music.app.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import com.github.dezzk.monjaro_music.R
import com.github.dezzk.monjaro_music.api.MultimediaApp
import com.github.dezzk.monjaro_music.app.MusicApp
import com.github.dezzk.monjaro_music.app.main.fitSystemPanels
import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Look
import com.github.dezzk.monjaro_music.cards.SegmentGroup
import com.github.dezzk.monjaro_music.cards.WindowLayout
import com.github.dezzk.monjaro_music.databinding.WidgetSettingsBinding
import java.io.Serializable

/**
 * Sets up one widget beside a preview of it. A launcher opens this when the widget is added, and
 * drops the widget again unless the user is done with it; the player opens it from its own settings.
 */
class WidgetSettingsActivity : AppCompatActivity() {

	private lateinit var binding: WidgetSettingsBinding
	private lateinit var panel: WidgetSettingsPanel
	private lateinit var samples: SegmentGroup<WidgetSample>
	private lateinit var times: SegmentGroup<Boolean>
	private lateinit var draft: Draft

	/** Everything on the screen. It survives a recreation, as at every day/night switch. */
	private data class Draft(
		val settings: WidgetSettings,
		/** The size the preview is tried at. */
		val size: WidgetSize,
		val tab: WidgetSettingsPanel.Tab = WidgetSettingsPanel.Tab.LOOK,
		val sample: WidgetSample = WidgetSample.MUSIC,
		/** Null until the user picks a time of day: the preview has the car's. */
		val night: Boolean? = null,
	) : Serializable

	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)
		val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
		val answer = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
		setResult(Activity.RESULT_CANCELED, answer)
		if (id == AppWidgetManager.INVALID_APPWIDGET_ID) return finish()

		val app = MusicApp.of(this)
		@Suppress("DEPRECATION")
		draft = savedInstanceState?.getSerializable(KEY_DRAFT) as Draft? ?: Draft(app.widgets.settings(id), app.widgets.size(id))

		binding = WidgetSettingsBinding.inflate(layoutInflater)
		setContentView(binding.root)
		fitSystemPanels(binding.root, this)
		// Beside the preview there would be no room left for the settings.
		if (WindowLayout.of(resources.configuration) != WindowLayout.FULL) {
			binding.previewCard.visibility = View.GONE
			binding.panel.root.layoutParams.width = ViewGroup.LayoutParams.MATCH_PARENT
		}
		binding.previewCard.clipToOutline = true

		val hasRadio = MultimediaApp.hasRadio(this)
		panel = WidgetSettingsPanel(binding.panel, hasRadio, app.player.state.skipSeconds, { change { copy(tab = it) } }) { settings ->
			change { copy(settings = settings, size = if (settings.look == this.settings.look) size else settings.look.trySize(size)) }
		}
		samples = SegmentGroup(binding.samples, WidgetSample.entries.filter { hasRadio || it != WidgetSample.RADIO }, { getString(it.label) }, R.layout.widget_preview_segment) {
			change { copy(sample = it) }
		}
		times = SegmentGroup(binding.times, listOf(false, true), { getString(if (it) R.string.widgetNight else R.string.widgetDay) }, R.layout.widget_preview_segment) {
			change { copy(night = it) }
		}
		binding.preview.onResize = { change { copy(size = it) } }
		binding.panel.reset.setOnClickListener { change { copy(settings = WidgetSettings()) } }
		binding.panel.done.setOnClickListener {
			app.widgets.save(id, draft.settings)
			setResult(Activity.RESULT_OK, answer)
			finish()
		}
		render()
	}

	override fun onSaveInstanceState(outState: Bundle) {
		super.onSaveInstanceState(outState)
		if (::draft.isInitialized) outState.putSerializable(KEY_DRAFT, draft)
	}

	private fun change(changed: Draft.() -> Draft) {
		draft = draft.changed()
		render()
	}

	private fun render() {
		val night = draft.night ?: resources.configuration.isNight
		panel.show(draft.tab, draft.settings)
		samples.choose(draft.sample)
		times.choose(night)
		binding.scene.setImageResource(sceneOf(night))
		binding.preview.show(WidgetPicture.Subject(draft.size, draft.settings, draft.sample, night))

		val look = getString(WidgetLayout.lookOf(draft.settings, draft.size).label)
		val name = if (draft.settings.look == Look.AUTO) getString(R.string.widgetLookPicked, look.lowercase()) else look
		binding.sizeLabel.text = getString(R.string.widgetLookAndSize, name, draft.size.label(this))
	}

	companion object {
		private const val KEY_DRAFT = "draft"

		fun intent(id: Int, context: Context): Intent =
			Intent(context, WidgetSettingsActivity::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)

		private val WidgetSample.label: Int get() = when (this) {
			WidgetSample.MUSIC -> R.string.widgetSampleMusic
			WidgetSample.BOOK -> R.string.widgetSampleAudiobook
			WidgetSample.RADIO -> com.github.dezzk.monjaro_music.cards.R.string.radioTitle
			WidgetSample.PAUSED -> R.string.widgetSamplePaused
		}
	}
}
