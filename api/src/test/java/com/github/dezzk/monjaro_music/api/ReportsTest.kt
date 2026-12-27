package com.github.dezzk.monjaro_music.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What another app gets is what the player and the radio said. */
class ReportsTest {

	private val track = Track(
		path = "/music/book.m4b",
		title = "Book",
		artist = "Author",
		album = "Series",
		duration = 200_000L,
		chapters = listOf(Chapter(0, 0L, "One"), Chapter(1, 60_000L, "")),
	)
	private val queue = PlayQueueState(listOf("/music/a.mp3", "/music/b.mp3"), index = 1, shuffle = true, repeat = RepeatMode.ONE, next = "/music/b.mp3")
	private val station = RadioStation(frequency = 10_180, psName = "Station")

	@Test
	fun theTrackAndTheQueueArriveWhole() {
		assertEquals(track, track.toReport().toTrack())
		assertEquals(queue, queue.toReport().toQueue())
		assertEquals(Track(), Track().toReport().toTrack())
		assertEquals(PlayQueueState(), PlayQueueState().toReport().toQueue())
	}

	@Test
	fun thePlayerArrivesWhole() {
		val state = PlayerState(track, playing = true, position = 61_000L, queue = queue, speed = 1.25F, skipSeconds = 30, sleepTimer = SleepTimerState(15, 42_000L), radioShown = true)

		assertEquals(state, state.toReport().toState(track, queue))
		assertNull(state.copy(sleepTimer = null).toReport().toState(track, queue).sleepTimer)
	}

	@Test
	fun theRadioArrivesWhole() {
		val seeking = RadioState(
			connection = RadioState.Connection.CONNECTED, station = station, playing = true, scanning = true, refreshing = true,
			stations = listOf(station), favorites = listOf(station), announcement = "Traffic", seekFrom = 10_000, seekUp = false,
		)

		assertEquals(seeking, seeking.toReport().toState())
		assertEquals(true, seeking.copy(seekUp = true).toReport().toState().seekUp)
		assertEquals(RadioState(), RadioState().toReport().toState())
	}

	@Test
	fun aNameFromANewerAppReadsAsTheDefault() {
		assertEquals(RepeatMode.OFF, queue.toReport().apply { repeat = "FADE" }.toQueue().repeat)
		assertEquals(RadioState.Connection.IDLE, RadioState().toReport().apply { connection = "SLEEPING" }.toState().connection)
	}
}
