package com.github.dezzk.monjaro_music.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HeadUnitTest {

	@Test
	fun onlyTheFirstMinutesCountAsAStart() {
		assertTrue(HeadUnit.justStarted(uptimeMillis = 45_000L))
		assertFalse(HeadUnit.justStarted(uptimeMillis = 10 * 60_000L))
	}
}
