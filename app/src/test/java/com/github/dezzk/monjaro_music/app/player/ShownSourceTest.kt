package com.github.dezzk.monjaro_music.app.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShownSourceTest {

	private val preferences = FakePreferences()
	private val shown = ShownSource(preferences)

	@Test
	fun theMusicShowsOnAFreshInstall() {
		assertFalse(shown.radio)
	}

	@Test
	fun theOneThatStartsToPlayIsShown() {
		shown.onRadioPlaying(true)
		assertTrue(shown.radio)

		shown.onMusicPlaying(true)
		assertFalse(shown.radio)
	}

	@Test
	fun lateReportsFromTheOneThatGivesWayChangeNothing() {
		shown.onRadioPlaying(true)
		shown.onMusicPlaying(true)
		shown.onRadioPlaying(true)
		assertFalse(shown.radio)

		shown.onRadioPlaying(false)
		shown.onRadioPlaying(true)
		shown.onMusicPlaying(true)
		assertTrue(shown.radio)
	}

	@Test
	fun aPauseChangesNothing() {
		shown.onRadioPlaying(true)
		shown.onRadioPlaying(false)
		shown.onMusicPlaying(false)

		assertTrue(shown.radio)
	}

	@Test
	fun theUserChoosesInSilenceToo() {
		shown.showRadio()
		assertTrue(shown.radio)

		shown.showMusic()
		assertFalse(shown.radio)
	}

	@Test
	fun theChoiceOutlivesARestart() {
		shown.showRadio()

		assertTrue(ShownSource(preferences).radio)
	}
}
