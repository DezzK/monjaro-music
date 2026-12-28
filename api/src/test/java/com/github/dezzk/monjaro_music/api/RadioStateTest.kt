package com.github.dezzk.monjaro_music.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RadioStateTest {

	private fun tuned(frequency: Int) = RadioStation(frequency = frequency, workStatus = WORK_STATE_PLAYING)
	private fun seeking(frequency: Int) = RadioStation(frequency = frequency, workStatus = RadioStation.WORK_STATE_SEEK)

	@Test
	fun aSeekRemembersWhereItStarted() {
		val state = RadioState(station = tuned(9560))
			.withStation(seeking(9600))
			.withStation(seeking(9700))

		assertTrue(state.seeking)
		assertEquals(9560, state.seekFrom)
	}

	@Test
	fun aSeekThatEndsForgetsWhereItStarted() {
		val state = RadioState(station = tuned(9560))
			.withStation(seeking(9600))
			.withStation(tuned(9790))

		assertFalse(state.seeking)
		assertNull(state.seekFrom)
	}

	@Test
	fun theWayTheAppSentOutlivesAStaleReportButNotTheSeek() {
		val sent = RadioState(station = tuned(9560)).copy(seekUp = true)

		// The service may report the old station once more before the seek starts.
		val stale = sent.withStation(tuned(9560))
		assertEquals(true, stale.seekUp)

		val started = stale.withStation(seeking(9600))
		assertEquals(true, started.seekUp)

		assertNull(started.withStation(tuned(9790)).seekUp)
	}

	@Test
	fun aNewStationListEndsTheRefresh() {
		val state = RadioState(refreshing = true).withStations(listOf(tuned(10180)))

		assertFalse(state.refreshing)
		assertEquals(1, state.stations.size)
	}

	@Test
	fun aRefreshWaitsForTheServiceAndForTheLastOne() {
		assertFalse(RadioState(connection = RadioState.Connection.CONNECTING).canRefresh)
		assertFalse(RadioState(connection = RadioState.Connection.CONNECTED, refreshing = true).canRefresh)
		assertTrue(RadioState(connection = RadioState.Connection.CONNECTED).canRefresh)
	}

	@Test
	fun onlyAFrequencyOnTheTunersBandsCountsAsTuned() {
		assertNull(RadioState(station = RadioStation(frequency = 0)).tuned)
		assertEquals(RadioBand.FM, RadioState(station = RadioStation(frequency = 0)).band)
		assertEquals(RadioBand.AM, RadioState(station = tuned(873)).band)
	}

	@Test
	fun favoritesAreMatchedByFrequency() {
		val state = RadioState(favorites = listOf(RadioStation(frequency = 10180, psName = "VOLNA FM")))

		assertTrue(state.isFavorite(RadioStation(frequency = 10180)))
		assertFalse(state.isFavorite(RadioStation(frequency = 10250)))
	}

	@Test
	fun favoritesFillUpAtTheHeadUnitsLimit() {
		val almost = RadioState(favorites = List(RadioState.FAVORITES_MAX - 1) { tuned(8750 + it * 10) })
		assertFalse(almost.favoritesFull)

		val full = almost.copy(favorites = almost.favorites + tuned(10800))
		assertTrue(full.favoritesFull)
	}

	@Test
	fun aCallThatSilencesTheRadioShowsUpInTheAnswer() {
		val playing = RadioState(connection = RadioState.Connection.CONNECTED).withPlaying(true)

		val answered = playing.withPlayingAnswer(false, askedAt = playing.playReports)

		assertFalse(answered.playing)
		assertTrue(answered.stopped)
	}

	@Test
	fun anAnswerOlderThanAReportIsDropped() {
		val playing = RadioState().withPlaying(true)
		val askedAt = playing.playReports
		// The radio stopped and started again while the question was on its way.
		val restarted = playing.withPlaying(false).withPlaying(true)

		assertTrue(restarted.withPlayingAnswer(false, askedAt).playing)
	}

	@Test
	fun onlyAReportStartsTheRadio() {
		val stopped = RadioState().withPlaying(false)

		assertFalse(stopped.withPlayingAnswer(true, askedAt = stopped.playReports).playing)
	}

	@Test
	fun aYesCountsWhenTheStartMayHaveBeenMissed() {
		val connected = RadioState(connection = RadioState.Connection.CONNECTED)

		assertTrue(connected.withPlayingAnswer(true, askedAt = 0, yesCounts = true).playing)
		// The radio stopped while the question was on its way.
		assertFalse(connected.withPlaying(false).withPlayingAnswer(true, askedAt = 0, yesCounts = true).playing)
	}

	@Test
	fun aRadioWithoutItsServiceDoesNotPlay() {
		val lost = RadioState(connection = RadioState.Connection.CONNECTED).withPlaying(true).connecting()

		assertFalse(lost.playing)
		assertFalse(lost.stopped)
	}

	@Test
	fun theRadioCountsAsStoppedOnlyWithTheServiceThere() {
		assertFalse(RadioState(connection = RadioState.Connection.CONNECTING).stopped)
		assertFalse(RadioState(connection = RadioState.Connection.CONNECTED, playing = true).stopped)
		assertTrue(RadioState(connection = RadioState.Connection.CONNECTED).stopped)
	}

	private companion object {
		// The tuner's "on" state, as the service reports a station that plays.
		const val WORK_STATE_PLAYING = 2
	}
}
