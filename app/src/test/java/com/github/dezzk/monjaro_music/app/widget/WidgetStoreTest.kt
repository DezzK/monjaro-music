package com.github.dezzk.monjaro_music.app.widget

import com.github.dezzk.monjaro_music.app.player.FakePreferences
import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Extra
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetStoreTest {

	private val preferences = FakePreferences()
	private val store = WidgetStore(preferences)

	/** Nothing here is a default, so a field left out of the store shows. */
	private val changed = WidgetSettings(
		look = WidgetSettings.Look.TALL,
		scale = 120,
		radius = 8,
		background = WidgetSettings.Background.NONE,
		opacity = 60,
		theme = WidgetSettings.Theme.DARK,
		ink = WidgetSettings.Ink.BLACK,
		accent = WidgetSettings.Accent.PINK,
		cover = false,
		artist = false,
		next = false,
		progress = WidgetSettings.Progress.LINE,
		extras = setOf(Extra.SKIP, Extra.VOLUME),
		source = WidgetSettings.Source.RADIO,
		tap = WidgetSettings.Tap.LIBRARY,
		idle = WidgetSettings.Idle.HIDE,
	)

	@Test
	fun everyWidgetHasItsOwnSettings() {
		store.save(7, changed)
		assertEquals(changed, store.settings(7))
		assertEquals(WidgetSettings(), store.settings(8))
	}

	@Test
	fun noExtrasIsNotTheDefault() {
		store.save(7, WidgetSettings(extras = emptySet()))
		assertTrue(store.settings(7).extras.isEmpty())
	}

	@Test
	fun nameFromAnotherVersionFallsBack() {
		store.save(7, changed)
		preferences.edit().putString("7.look", "HOLOGRAM").putString("7.extras", "SKIP,TELEPORT").apply()
		assertEquals(changed.copy(look = WidgetSettings.Look.AUTO, extras = setOf(Extra.SKIP)), store.settings(7))
	}

	@Test
	fun deletedWidgetLeavesNothing() {
		store.save(7, changed)
		store.saveMeasured(7, null, WidgetSize(300, 200))
		store.delete(7)
		assertTrue(preferences.all.isEmpty())
	}

	@Test
	fun settingsFollowNewIds() {
		store.save(7, changed)
		store.save(8, WidgetSettings(scale = 90))
		store.move(mapOf(7 to 8, 8 to 9)) // the ids may overlap
		assertEquals(changed, store.settings(8))
		assertEquals(90, store.settings(9).scale)
		assertEquals(WidgetSettings(), store.settings(7))
	}

	@Test
	fun measuredSizeHoldsUntilTheLauncherReportsAnother() {
		val reported = WidgetSize(620, 200)
		store.saveMeasured(7, reported, WidgetSize(604, 184))
		assertEquals(WidgetSize(604, 184), store.measured(7, reported))
		assertNull(store.measured(7, WidgetSize(700, 200)))
		store.saveMeasured(7, null, WidgetSize(500, 90))
		assertEquals(WidgetSize(500, 90), store.measured(7, null))
	}
}
