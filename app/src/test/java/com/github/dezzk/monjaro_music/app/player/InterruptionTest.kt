package com.github.dezzk.monjaro_music.app.player

import android.media.AudioManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InterruptionTest {

	private val interruption = Interruption()

	private fun borrowed(playing: Boolean) = interruption.onFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT, playing)
	private fun takenForGood(playing: Boolean) = interruption.onFocusChange(AudioManager.AUDIOFOCUS_LOSS, playing)
	private fun returned() = interruption.onFocusChange(AudioManager.AUDIOFOCUS_GAIN, playing = false)

	@Test
	fun aCallPausesTheMusicAndItsEndResumesIt() {
		assertEquals(FocusResponse.PAUSE, borrowed(playing = true))
		assertTrue(interruption.ongoing)
		assertEquals(FocusResponse.RESUME, returned())
		assertFalse(interruption.ongoing)
	}

	@Test
	fun pausedMusicStaysPausedAfterACall() {
		assertEquals(FocusResponse.NONE, borrowed(playing = false))
		assertEquals(FocusResponse.NONE, returned())
	}

	@Test
	fun pausingDuringTheCallKeepsTheMusicPausedAfterIt() {
		borrowed(playing = true)
		interruption.end()

		assertEquals(FocusResponse.NONE, returned())
	}

	@Test
	fun theRingAndTheCallAreOneInterruption() {
		borrowed(playing = true)
		assertEquals(FocusResponse.NONE, borrowed(playing = false))

		assertEquals(FocusResponse.RESUME, returned())
	}

	@Test
	fun anAppThatTakesTheSoundForGoodIsNotInterrupted() {
		assertEquals(FocusResponse.PAUSE, takenForGood(playing = true))
		assertEquals(FocusResponse.NONE, returned())
	}

	@Test
	fun anAppThatTakesTheSoundForGoodDuringTheCallEndsTheWait() {
		borrowed(playing = true)
		takenForGood(playing = false)

		assertEquals(FocusResponse.NONE, returned())
	}

	@Test
	fun oneCallResumesTheMusicOnce() {
		borrowed(playing = true)
		returned()

		assertEquals(FocusResponse.NONE, returned())
	}
}
