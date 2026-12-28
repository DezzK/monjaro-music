package com.github.dezzk.monjaro_music.app.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OtherSoundTest {

	private val other = OtherSound()

	@Test
	fun aPressInSilenceIsForThePlayer() {
		other.onChange(sounds = false, now = 1_000L)

		assertFalse(other.answered(pressedAt = 1_200L))
	}

	@Test
	fun anAppThatSoundsAnswersThePress() {
		other.onChange(sounds = true, now = 1_000L)

		assertTrue(other.answered(pressedAt = 90_000L))
	}

	@Test
	fun aPressThatPausesTheOtherAppIsItsOwn() {
		other.onChange(sounds = true, now = 1_000L)
		// The other app hears of the press a little earlier or a little later than the player.
		other.onChange(sounds = false, now = 60_000L)

		assertTrue(other.answered(pressedAt = 60_050L))
		assertTrue(other.answered(pressedAt = 59_900L))
		assertFalse(other.answered(pressedAt = 70_000L))
	}

	@Test
	fun anAppThatHasSoundedGetsLongerToGoOn() {
		val silent = other.answerMillis
		other.onChange(sounds = true, now = 1_000L)
		other.onChange(sounds = false, now = 60_000L)

		assertTrue(other.answerMillis > silent)
	}

	@Test
	fun theMusicMakesTheOtherAppHistory() {
		val silent = other.answerMillis
		other.onChange(sounds = true, now = 1_000L)
		other.forget()
		assertFalse(other.answered(pressedAt = 1_100L))

		other.onChange(sounds = true, now = 2_000L)
		other.onChange(sounds = false, now = 3_000L)
		other.forget()
		assertFalse(other.answered(pressedAt = 3_100L))
		assertEquals(silent, other.answerMillis)
	}
}
