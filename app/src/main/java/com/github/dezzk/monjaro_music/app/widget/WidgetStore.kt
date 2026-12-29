package com.github.dezzk.monjaro_music.app.widget

import android.content.SharedPreferences

/** The settings of every placed widget and what is known of its size, by the id the system gave it. */
class WidgetStore(private val preferences: SharedPreferences) {

	/** A widget nobody has set up yet has the defaults. */
	fun settings(id: Int): WidgetSettings {
		val base = WidgetSettings()
		return WidgetSettings(
			look = read(id, LOOK, base.look),
			scale = preferences.getInt(key(id, SCALE), base.scale),
			radius = preferences.getInt(key(id, RADIUS), base.radius),
			background = read(id, BACKGROUND, base.background),
			opacity = preferences.getInt(key(id, OPACITY), base.opacity),
			theme = read(id, THEME, base.theme),
			ink = read(id, INK, base.ink),
			accent = read(id, ACCENT, base.accent),
			cover = preferences.getBoolean(key(id, COVER), base.cover),
			artist = preferences.getBoolean(key(id, ARTIST), base.artist),
			next = preferences.getBoolean(key(id, NEXT), base.next),
			progress = read(id, PROGRESS, base.progress),
			extras = preferences.getString(key(id, EXTRAS), null)?.let(::extrasFrom) ?: base.extras,
			source = read(id, SOURCE, base.source),
			tap = read(id, TAP, base.tap),
			idle = read(id, IDLE, base.idle),
		)
	}

	fun save(id: Int, settings: WidgetSettings) = edit {
		putString(key(id, LOOK), settings.look.name)
		putInt(key(id, SCALE), settings.scale)
		putInt(key(id, RADIUS), settings.radius)
		putString(key(id, BACKGROUND), settings.background.name)
		putInt(key(id, OPACITY), settings.opacity)
		putString(key(id, THEME), settings.theme.name)
		putString(key(id, INK), settings.ink.name)
		putString(key(id, ACCENT), settings.accent.name)
		putBoolean(key(id, COVER), settings.cover)
		putBoolean(key(id, ARTIST), settings.artist)
		putBoolean(key(id, NEXT), settings.next)
		putString(key(id, PROGRESS), settings.progress.name)
		putString(key(id, EXTRAS), settings.extras.joinToString(SEPARATOR) { it.name })
		putString(key(id, SOURCE), settings.source.name)
		putString(key(id, TAP), settings.tap.name)
		putString(key(id, IDLE), settings.idle.name)
	}

	/** The size a tap showed while the launcher reported [reported]; null before one, or once that has changed. */
	fun measured(id: Int, reported: WidgetSize?): WidgetSize? {
		if (preferences.getString(key(id, MEASURED_UNDER), null) != reported.toString()) return null
		val width = preferences.getInt(key(id, MEASURED_WIDTH), 0)
		val height = preferences.getInt(key(id, MEASURED_HEIGHT), 0)
		return if (width > 0 && height > 0) WidgetSize(width, height) else null
	}

	fun saveMeasured(id: Int, reported: WidgetSize?, measured: WidgetSize) = edit {
		putString(key(id, MEASURED_UNDER), reported.toString())
		putInt(key(id, MEASURED_WIDTH), measured.width)
		putInt(key(id, MEASURED_HEIGHT), measured.height)
	}

	fun delete(id: Int) = edit { KEYS.forEach { remove(key(id, it)) } }

	/** The system gave the widgets new ids, as after a restore from a backup. */
	fun move(ids: Map<Int, Int>) {
		val moved = ids.map { (old, new) -> new to settings(old) }
		ids.keys.forEach(::delete)
		moved.forEach { (id, settings) -> save(id, settings) }
	}

	private inline fun <reified T : Enum<T>> read(id: Int, name: String, default: T): T =
		named<T>(preferences.getString(key(id, name), null)) ?: default

	private fun extrasFrom(names: String): Set<WidgetSettings.Extra> =
		names.split(SEPARATOR).mapNotNull { named<WidgetSettings.Extra>(it) }.toSet()

	private fun edit(change: SharedPreferences.Editor.() -> Unit) = preferences.edit().apply(change).apply()

	private fun key(id: Int, name: String) = "$id.$name"

	private companion object {
		const val SEPARATOR = ","

		const val LOOK = "look"
		const val SCALE = "scale"
		const val RADIUS = "radius"
		const val BACKGROUND = "background"
		const val OPACITY = "opacity"
		const val THEME = "theme"
		const val INK = "ink"
		const val ACCENT = "accent"
		const val COVER = "cover"
		const val ARTIST = "artist"
		const val NEXT = "next"
		const val PROGRESS = "progress"
		const val EXTRAS = "extras"
		const val SOURCE = "source"
		const val TAP = "tap"
		const val IDLE = "idle"
		const val MEASURED_UNDER = "measuredUnder"
		const val MEASURED_WIDTH = "measuredWidth"
		const val MEASURED_HEIGHT = "measuredHeight"

		val KEYS = listOf(
			LOOK, SCALE, RADIUS, BACKGROUND, OPACITY, THEME, INK, ACCENT, COVER, ARTIST, NEXT, PROGRESS, EXTRAS, SOURCE, TAP, IDLE,
			MEASURED_UNDER, MEASURED_WIDTH, MEASURED_HEIGHT,
		)
	}
}

/** Null for a name this version does not know. */
internal inline fun <reified T : Enum<T>> named(name: String?): T? = enumValues<T>().firstOrNull { it.name == name }
