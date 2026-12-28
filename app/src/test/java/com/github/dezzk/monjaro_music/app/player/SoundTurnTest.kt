package com.github.dezzk.monjaro_music.app.player

import com.github.dezzk.monjaro_music.app.player.SoundTurn.Holder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundTurnTest {

	private val preferences = FakePreferences()
	private var releases = 0
	private val turn = SoundTurn(preferences) { releases++ }

	@Test
	fun theMusicHasTheTurnOnAFreshInstall() {
		assertFalse(turn.radioShown)
		assertEquals(Holder.MUSIC, turn.holder)
	}

	@Test
	fun theRadioTakesTheTurnWhenItStarts() {
		turn.onRadioPlaying(true)

		assertTrue(turn.radioShown)
		assertEquals(Holder.RADIO, turn.holder)
	}

	@Test
	fun theMusicTellsTheMultimediaAppToLetTheKeysGo() {
		turn.onRadioPlaying(true)
		turn.toMusic()

		assertEquals(Holder.MUSIC, turn.holder)
		assertEquals(1, releases)
	}

	@Test
	fun aLateReportFromTheRadioDoesNotTakeTheTurnBack() {
		turn.onRadioPlaying(true)
		turn.toMusic()
		turn.onRadioPlaying(true)
		assertEquals(Holder.MUSIC, turn.holder)

		turn.onRadioPlaying(false)
		turn.onRadioPlaying(true)
		assertEquals(Holder.RADIO, turn.holder)
	}

	@Test
	fun aPauseChangesNothing() {
		turn.onRadioPlaying(true)
		turn.onRadioPlaying(false)

		assertEquals(Holder.RADIO, turn.holder)
	}

	@Test
	fun anotherAppTakesTheKeysAndLeavesTheScreensAlone() {
		turn.onSoundTaken()

		assertEquals(Holder.OTHER_APP, turn.holder)
		assertFalse(turn.radioShown)
	}

	@Test
	fun theRadioThatTakesTheSoundIsNoOtherApp() {
		// The system's word about the lost sound and the radio's about its start come in any order.
		turn.onSoundTaken()
		turn.onRadioPlaying(true)
		assertEquals(Holder.RADIO, turn.holder)

		turn.onSoundTaken()
		assertEquals(Holder.RADIO, turn.holder)
	}

	@Test
	fun theTurnOutlivesARestartOfTheApp() {
		turn.toRadio()
		assertEquals(Holder.RADIO, SoundTurn(preferences) {}.holder)

		turn.toMusic()
		turn.onSoundTaken()
		assertEquals(Holder.OTHER_APP, SoundTurn(preferences) {}.holder)
	}

	@Test
	fun theOtherAppDoesNotOutliveTheHeadUnit() {
		turn.onSoundTaken()
		turn.onHeadUnitStarted()
		assertEquals(Holder.MUSIC, turn.holder)

		turn.toRadio()
		turn.onHeadUnitStarted()
		assertEquals(Holder.RADIO, turn.holder)
	}
}
