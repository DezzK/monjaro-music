package com.github.dezzk.monjaro_music.app.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportedPositionTest {

	private val reported = ReportedPosition()

	@Test
	fun playbackAtTheReportedSpeedNeedsNoNewReport() {
		reported.report(position = 10_000L, speed = 1.5F, now = 100_000L)

		assertFalse(reported.isOff(position = 25_000L, now = 110_000L))
		assertFalse(reported.isOff(position = 24_300L, now = 110_000L)) // a slow start
	}

	@Test
	fun aJumpEitherWayIsReported() {
		reported.report(position = 10_000L, speed = 1F, now = 100_000L)

		assertTrue(reported.isOff(position = 71_000L, now = 101_000L))
		assertTrue(reported.isOff(position = 0L, now = 101_000L))
	}

	@Test
	fun onPauseThePositionStandsStill() {
		reported.report(position = 10_000L, speed = 0F, now = 100_000L)

		assertFalse(reported.isOff(position = 10_000L, now = 500_000L))
		assertTrue(reported.isOff(position = 12_000L, now = 500_000L))
	}
}
