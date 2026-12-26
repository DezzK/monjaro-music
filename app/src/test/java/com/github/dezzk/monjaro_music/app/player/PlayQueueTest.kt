package com.github.dezzk.monjaro_music.app.player

import com.github.dezzk.monjaro_music.api.PlayQueueState
import com.github.dezzk.monjaro_music.api.RepeatMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class PlayQueueTest {

	private val preferences = FakePreferences()

	private fun queueOf(vararg tracks: String, current: String = tracks.first()) = PlayQueue(preferences).apply {
		replace(tracks.toList())
		setTrack(current)
	}

	@Test
	fun appendedTracksSurviveARestart() {
		queueOf("a", "b").append(listOf("c", "d"))

		assertEquals(listOf("a", "b", "c", "d"), PlayQueue(preferences).items)
	}

	@Test
	fun indentationFromThePreferencesFileIsNotATrack() {
		queueOf("a", "b")
		// What the XML file hands back after a restart: the saved value plus the closing tag's indentation.
		val saved = preferences.getString(SavedState.Key.PLAYLIST, null)
		preferences.edit().putString(SavedState.Key.PLAYLIST, "$saved    ").apply()

		assertEquals(listOf("a", "b"), PlayQueue(preferences).items)
	}

	@Test
	fun appendLeavesOutQueuedTracks() {
		val queue = queueOf("a", "b")
		queue.append(listOf("b", "c"))

		assertEquals(listOf("a", "b", "c"), queue.items)
	}

	@Test
	fun removingAnEarlierTrackKeepsTheCurrentOne() {
		val queue = queueOf("a", "b", "c", "d", current = "c")
		queue.remove(listOf("a"))

		assertEquals("c", queue.getTrackByIndex(queue.index))
		assertEquals("d", queue.getNextTrack(false))
	}

	@Test
	fun removingTheCurrentTrackPlaysTheOneAfterItNext() {
		val queue = queueOf("a", "b", "c", current = "b")
		queue.remove(listOf("b"))

		assertEquals("c", queue.getNextTrack(false))
	}

	@Test
	fun clearUpcomingLeavesOnlyTheCurrentTrack() {
		val queue = queueOf("a", "b", "c", current = "b")
		queue.clearUpcoming()

		assertEquals(listOf("b"), queue.items)
		assertEquals(0, queue.index)
	}

	@Test
	fun peekNextFollowsTheRepeatMode() {
		val queue = queueOf("a", "b", current = "b")
		assertNull(queue.peekNext()) // the end of the queue

		queue.cycleRepeatMode() // repeat the queue
		assertEquals("a", queue.peekNext())

		queue.cycleRepeatMode() // repeat one
		assertEquals("b", queue.peekNext())
	}

	@Test
	fun theQueueStopsAtItsEndUnlessItRepeats() {
		val queue = queueOf("a", "b", current = "b")

		assertNull(queue.getNextTrack(onComplete = true))
		queue.setTrack("b")
		assertEquals("a", queue.getNextTrack(onComplete = false)) // "next" by hand wraps around
	}

	@Test
	fun repeatOneReplaysOnlyWhenTheTrackEnds() {
		val queue = queueOf("a", "b")
		queue.cycleRepeatMode()
		queue.cycleRepeatMode()

		assertEquals("a", queue.getNextTrack(onComplete = true))
		assertEquals("b", queue.getNextTrack(onComplete = false))
	}

	@Test
	fun shuffleNeverPicksThePlayingTrack() {
		val queue = queueOf("a", "b", current = "a")
		queue.toggleShuffle()

		repeat(50) {
			queue.setTrack("a")
			assertEquals("b", queue.getNextTrack(false))
		}
	}

	@Test
	fun clearingAfterTheCurrentTrackWasRemovedEmptiesTheQueue() {
		val queue = queueOf("a", "b", "c", current = "b")
		queue.remove(listOf("b"))
		queue.clearUpcoming()

		assertEquals(emptyList<String>(), queue.items)
	}

	@Test
	fun fileNamesWithSemicolonsSurviveARestart() {
		queueOf("/music/a;b.mp3")

		assertEquals(listOf("/music/a;b.mp3"), PlayQueue(preferences).items)
	}

	@Test
	fun aQueueSavedTheOldWayStillLoads() {
		preferences.edit().putString(SavedState.Key.PLAYLIST, "/music/a.mp3;/music/b.mp3").apply()

		assertEquals(listOf("/music/a.mp3", "/music/b.mp3"), PlayQueue(preferences).items)
	}

	@Test
	fun theStateIsMadeAnewOnlyAfterAChange() {
		val queue = queueOf("a", "b", "c")
		val changes = listOf<PlayQueue.() -> Unit>(
			{ setTrack("b") }, { getNextTrack(false) }, { getPreviousTrack() }, { toggleShuffle() }, { cycleRepeatMode() },
			{ append(listOf("d")) }, { remove(listOf("a")) }, { clearUpcoming() }, { replace(listOf("e")) },
		)
		for (change in changes) {
			val before = queue.state
			assertSame(before, queue.state)
			queue.change()
			assertNotEquals(before, queue.state)
		}
	}

	@Test
	fun theStateTellsWhatTheQueueHolds() {
		val queue = queueOf("a", "b", current = "b")
		queue.cycleRepeatMode()

		assertEquals(PlayQueueState(listOf("a", "b"), index = 1, repeat = RepeatMode.ALL, next = "a"), queue.state)
	}
}
