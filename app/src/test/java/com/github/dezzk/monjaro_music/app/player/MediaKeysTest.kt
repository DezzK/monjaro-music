package com.github.dezzk.monjaro_music.app.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaKeysTest {

	private val preferences = FakePreferences()
	private var releases = 0
	private val keys = MediaKeys(preferences) { releases++ }

	@Test
	fun thePlayerAnswersTheKeysOnAFreshInstall() {
		assertTrue(keys.ours)
	}

	@Test
	fun claimingTellsTheMultimediaAppToLetGo() {
		keys.handOver()
		keys.claim()

		assertTrue(keys.ours)
		assertEquals(1, releases)
	}

	@Test
	fun theRadioStartingTakesTheKeys() {
		keys.onRadioPlaying(true)

		assertFalse(keys.ours)
	}

	@Test
	fun aLateReportFromAPlayingRadioDoesNotTakeTheKeysBack() {
		keys.onRadioPlaying(true)
		keys.claim()
		keys.onRadioPlaying(true)

		assertTrue(keys.ours)
	}

	@Test
	fun theRadioStartingAgainTakesTheKeysAgain() {
		keys.onRadioPlaying(true)
		keys.claim()
		keys.onRadioPlaying(false)
		keys.onRadioPlaying(true)

		assertFalse(keys.ours)
	}

	@Test
	fun theChoiceOutlivesARestart() {
		keys.handOver()

		assertFalse(MediaKeys(preferences) {}.ours)
	}
}
