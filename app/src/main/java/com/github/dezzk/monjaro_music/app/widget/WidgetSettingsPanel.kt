package com.github.dezzk.monjaro_music.app.widget

import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.LayoutRes
import androidx.annotation.StringRes
import com.github.dezzk.monjaro_music.R
import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Accent
import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Background
import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Extra
import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Idle
import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Ink
import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Look
import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Progress
import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Source
import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Tap
import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Theme
import com.github.dezzk.monjaro_music.cards.SegmentGroup
import com.github.dezzk.monjaro_music.databinding.WidgetSettingsPanelBinding
import com.github.dezzk.monjaro_music.databinding.WidgetSettingsStepperBinding
import com.github.dezzk.monjaro_music.cards.R as CardsR

/** The controls for one widget's settings, on four tabs. */
class WidgetSettingsPanel(
	private val binding: WidgetSettingsPanelBinding,
	/** Without a radio its choices would do nothing. */
	hasRadio: Boolean,
	skipSeconds: Int,
	private val onTab: (Tab) -> Unit,
	private val onChange: (WidgetSettings) -> Unit,
) {
	enum class Tab(@StringRes val label: Int) {
		LOOK(R.string.widgetTabLook), BACKGROUND(R.string.widgetTabBackground), CONTENT(R.string.widgetTabContent), BEHAVIOR(R.string.widgetTabBehavior),
	}

	private val context = binding.root.context
	private var shown = WidgetSettings()

	private val tabs = segments(binding.tabs, Tab.entries, EVEN_SEGMENT, { it.label }, onTab)

	private val looks = Look.entries.associateWith { look ->
		child<ViewGroup>(R.layout.widget_settings_look, if (look < Look.SQUARE) binding.looksUpper else binding.looksLower).apply {
			findViewById<ImageView>(R.id.lookIcon).setImageResource(look.icon)
			findViewById<TextView>(R.id.lookName).setText(look.label)
			setOnClickListener { onChange(shown.copy(look = look)) }
		}
	}
	private val scale = Stepper(binding.scale, R.string.widgetScale, WidgetSettings.SCALES) { shown.copy(scale = it) }
	private val radius = Stepper(binding.radius, R.string.widgetRadius, WidgetSettings.RADII) { shown.copy(radius = it) }

	private val background = choice(binding.background, Background.entries, {
		when (it) {
			Background.CARD -> R.string.widgetBackgroundCard
			Background.COVER -> R.string.widgetFromCover
			Background.NONE -> R.string.widgetBackgroundNone
		}
	}) { shown.copy(background = it) }
	private val opacity = Stepper(binding.opacity, R.string.widgetOpacity, WidgetSettings.OPACITIES) { shown.copy(opacity = it) }
	private val theme = choice(binding.theme, Theme.entries, {
		when (it) {
			Theme.CAR -> R.string.widgetThemeCar
			Theme.LIGHT -> R.string.widgetThemeLight
			Theme.DARK -> R.string.widgetThemeDark
		}
	}) { shown.copy(theme = it) }
	private val ink = choice(binding.ink, Ink.entries, {
		when (it) {
			Ink.WHITE -> R.string.widgetInkWhite
			Ink.BLACK -> R.string.widgetInkBlack
		}
	}) { shown.copy(ink = it) }
	private val accents = Accent.entries.associateWith { accent ->
		child<ImageView>(R.layout.widget_settings_swatch, binding.accents).apply {
			contentDescription = context.getString(accent.label)
			if (accent == Accent.COVER) showSampleCover() else setImageDrawable(GradientDrawable().apply {
				shape = GradientDrawable.OVAL
				setColor(WidgetPalette.swatch(accent, context))
			})
			setOnClickListener { onChange(shown.copy(accent = accent)) }
		}
	}

	private val cover = chip(binding.parts, context.getString(R.string.widgetCover)) { it.copy(cover = !it.cover) }
	private val artist = chip(binding.parts, context.getString(R.string.widgetArtist)) { it.copy(artist = !it.artist) }
	private val next = chip(binding.parts, context.getString(R.string.widgetNextTrack)) { it.copy(next = !it.next) }
	private val progress = choice(binding.progress, Progress.entries, {
		when (it) {
			Progress.NONE -> R.string.widgetProgressNone
			Progress.LINE -> R.string.widgetProgressLine
			Progress.TIME -> R.string.widgetProgressTime
		}
	}) { shown.copy(progress = it) }
	private val extras = Extra.entries.filter { hasRadio || !it.ofRadio }.associateWith { extra ->
		chip(binding.extras, context.getString(extra.label, skipSeconds)) { it.copy(extras = if (extra in it.extras) it.extras - extra else it.extras + extra) }
	}

	private val source = choice(binding.source, Source.entries, {
		when (it) {
			Source.ANY -> R.string.widgetSourceAny
			Source.MUSIC -> R.string.widgetSourceMusic
			Source.RADIO -> R.string.widgetSourceRadio
		}
	}, EVEN_SEGMENT) { shown.copy(source = it) }
	private val tap = choice(binding.tap, Tap.entries, {
		when (it) {
			Tap.PLAYER -> R.string.widgetTapPlayer
			Tap.LIBRARY -> R.string.widgetTapLibrary
			Tap.NOTHING -> R.string.widgetTapNothing
		}
	}, EVEN_SEGMENT) { shown.copy(tap = it) }
	private val idle = choice(binding.idle, Idle.entries, {
		when (it) {
			Idle.LAST_TRACK -> R.string.widgetIdleLast
			Idle.HIDE -> R.string.widgetIdleHide
		}
	}, EVEN_SEGMENT) { shown.copy(idle = it) }

	init {
		binding.sourceRow.showIf(hasRadio)
	}

	fun show(tab: Tab, settings: WidgetSettings) {
		tabs.choose(tab)
		val pages = mapOf(Tab.LOOK to binding.lookPage, Tab.BACKGROUND to binding.backgroundPage, Tab.CONTENT to binding.contentPage, Tab.BEHAVIOR to binding.behaviorPage)
		for ((of, page) in pages) page.showIf(of == tab)

		shown = settings
		val bare = settings.background == Background.NONE
		looks.mark(settings.look)
		scale.show(settings.scale, percent(settings.scale))
		radius.show(settings.radius, settings.radius.toString(), enabled = !bare)

		background.choose(settings.background)
		opacity.show(settings.opacity, if (bare) NO_VALUE else percent(settings.opacity), enabled = !bare)
		// Without a background there is no theme, only the color of the texts.
		binding.themeRow.showIf(!bare)
		binding.inkRow.showIf(bare)
		theme.choose(settings.theme)
		ink.choose(settings.ink)
		// Over a cover the texts are white by day as well.
		val themed = settings.background != Background.COVER
		binding.themeRow.alpha = if (themed) 1F else DIMMED
		theme.setEnabled(themed)
		accents.mark(settings.accent)

		cover.isActivated = settings.cover
		artist.isActivated = settings.artist
		next.isActivated = settings.next
		progress.choose(settings.progress)
		for ((extra, chip) in extras) chip.isActivated = extra in settings.extras

		source.choose(settings.source)
		tap.choose(settings.tap)
		idle.choose(settings.idle)
	}

	// The controls

	/** A value that goes up and down by the step of [values]. */
	private inner class Stepper(private val row: WidgetSettingsStepperBinding, @StringRes name: Int, private val values: IntProgression, private val with: (Int) -> WidgetSettings) {
		private var value = values.first

		init {
			row.stepperName.setText(name)
			row.stepperLess.setOnClickListener { step(-values.step) }
			row.stepperMore.setOnClickListener { step(values.step) }
		}

		private fun step(by: Int) = onChange(with((value + by).coerceIn(values.first, values.last)))

		fun show(value: Int, text: String, enabled: Boolean = true) {
			this.value = value
			row.stepperValue.text = text
			row.root.alpha = if (enabled) 1F else DIMMED
			row.stepperLess.isEnabled = enabled && value > values.first
			row.stepperMore.isEnabled = enabled && value < values.last
		}
	}

	private fun <T> choice(container: ViewGroup, options: List<T>, label: (T) -> Int, @LayoutRes segment: Int = CardsR.layout.segment, with: (T) -> WidgetSettings) =
		segments(container, options, segment, label) { onChange(with(it)) }

	private fun <T> segments(container: ViewGroup, options: List<T>, @LayoutRes segment: Int, label: (T) -> Int, onPick: (T) -> Unit) =
		SegmentGroup(container, options, { context.getString(label(it)) }, segment, onPick)

	private fun chip(container: ViewGroup, name: String, toggled: (WidgetSettings) -> WidgetSettings): TextView = child<TextView>(R.layout.widget_settings_chip, container).apply {
		text = name
		setOnClickListener { onChange(toggled(shown)) }
	}

	private fun <T : View> child(@LayoutRes layout: Int, container: ViewGroup): T {
		@Suppress("UNCHECKED_CAST")
		val view = LayoutInflater.from(container.context).inflate(layout, container, false) as T
		container.addView(view)
		return view
	}

	private fun ImageView.showSampleCover() {
		val side = resources.getDimensionPixelSize(R.dimen.widgetSwatch)
		setImageBitmap(WidgetArt(resources.displayMetrics.density).rounded(WidgetSample.cover("", side, context), side, side, side / 2F))
	}

	private fun <T> Map<T, View>.mark(chosen: T) = forEach { (option, view) -> view.isActivated = option == chosen }

	private fun View.showIf(shown: Boolean) {
		visibility = if (shown) View.VISIBLE else View.GONE
	}

	private fun percent(value: Int) = context.getString(R.string.widgetPercent, value)

	private companion object {
		val EVEN_SEGMENT = R.layout.widget_settings_segment_even
		const val DIMMED = 0.4F
		const val NO_VALUE = "—"

		@get:StringRes
		val Accent.label: Int get() = when (this) {
			Accent.BLUE -> R.string.widgetAccentBlue
			Accent.TEAL -> R.string.widgetAccentTeal
			Accent.AMBER -> R.string.widgetAccentAmber
			Accent.PINK -> R.string.widgetAccentPink
			Accent.PLAIN -> R.string.widgetAccentPlain
			Accent.COVER -> R.string.widgetFromCover
		}

		@get:StringRes
		val Extra.label: Int get() = when (this) {
			Extra.MODES -> R.string.widgetExtraModes
			Extra.SKIP -> R.string.widgetExtraSkip
			Extra.VOLUME -> R.string.widgetExtraVolume
			Extra.FAVORITE -> R.string.widgetExtraFavorite
			Extra.SOURCE -> R.string.widgetExtraSource
		}

		val Extra.ofRadio: Boolean get() = this == Extra.FAVORITE || this == Extra.SOURCE
	}
}
