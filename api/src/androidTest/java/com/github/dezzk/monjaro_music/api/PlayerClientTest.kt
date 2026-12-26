package com.github.dezzk.monjaro_music.api

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Drives an installed Monjaro Music from another app: this test's APK, signed with the same debug
 * key. It plays silent files of its own: `./gradlew :app:installDebug :api:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class PlayerClientTest {

	private val instrumentation = InstrumentationRegistry.getInstrumentation()
	private val client = PlayerClient(instrumentation.context)
	private val tracks = listOf("a", "b", "c").map { silence("$it.wav").path }

	@Before
	fun connect() {
		for (permission in listOf("READ", "WRITE")) shell("pm grant ${MonjaroMusic.PACKAGE} android.permission.${permission}_EXTERNAL_STORAGE")
		onMain { client.start() }
		await("connected") { client.connected }
		onMain { client.playTracks(tracks) }
		await("the first track plays") { it.playing && it.track.path == tracks[0] && it.queue.tracks == tracks }
	}

	@After
	fun disconnect() {
		onMain { client.pause() }
		await("paused") { !it.playing }
		onMain { client.stop() }
	}

	@Test
	fun tellsWhatPlays() {
		assertEquals("a", client.state.track.title)
		assertEquals(SECONDS * 1000L, client.state.track.duration)
		assertEquals(tracks[1], client.state.queue.next)
		await("the position moves") { it.position > 1500 }
	}

	@Test
	fun drivesPlayback() {
		onMain { client.next() }
		await("the second track") { it.track.path == tracks[1] && it.playing && it.queue.index == 1 }
		onMain { client.previous() }
		await("the first track again") { it.track.path == tracks[0] }
		onMain { client.pause() }
		await("paused") { !it.playing }
		onMain { client.seekTo(30_000L) }
		await("at half a minute") { it.position == 30_000L }
		onMain { client.setSkipSeconds(10) }
		onMain { client.skipBack() }
		await("ten seconds back") { it.position == 20_000L }
		onMain { client.play() }
		await("plays on from there") { it.playing && it.position in 20_000L..40_000L }
	}

	@Test
	fun editsTheQueue() {
		onMain { client.removeFromQueue(tracks.subList(1, 2)) }
		await("two tracks left") { it.queue.tracks == listOf(tracks[0], tracks[2]) }
		onMain { client.enqueue(tracks) }
		await("only the missing one is added") { it.queue.tracks == listOf(tracks[0], tracks[2], tracks[1]) }
		onMain { client.playFromQueue(tracks[2]) }
		await("a queued track plays") { it.track.path == tracks[2] && it.queue.index == 1 }
		onMain { client.clearQueue() }
		await("only the current one left") { it.queue.tracks == listOf(tracks[2]) }
		onMain { client.playFolderFrom(tracks[1]) }
		await("the folder from the second track") { it.queue.tracks == listOf(tracks[1], tracks[2], tracks[0]) }

		val (shuffle, repeat) = client.state.queue.let { it.shuffle to it.repeat }
		onMain { client.toggleShuffle() }
		await("shuffle switched") { it.queue.shuffle != shuffle }
		onMain { client.toggleShuffle() }
		repeat(RepeatMode.entries.size) { onMain { client.cycleRepeat() } }
		await("both modes back") { it.queue.shuffle == shuffle && it.queue.repeat == repeat }
	}

	/** One binder call carries less than a megabyte, for all calls on their way together. */
	@Test
	fun aHugeQueueTravelsBothWays() {
		val folder = "/storage/emulated/0/Music/" + "long folder name ".repeat(10)
		val many = List(10_000) { "$folder/$it.mp3" }
		onMain { client.enqueue(many) }
		await("every track arrived") { it.queue.tracks == tracks + many }
		onMain { client.clearQueue() }
		await("cleared") { it.queue.tracks.size == 1 }
	}

	@Test
	fun thePlayerKeepsItsLimits() {
		onMain { client.setSpeed(100F) }
		await("the top speed") { it.speed == PlayerSettings.SPEED_MAX }
		onMain { client.setSpeed(PlayerSettings.SPEED_DEFAULT) }
		await("the usual speed") { it.speed == PlayerSettings.SPEED_DEFAULT }
		onMain { client.startSleepTimer(15) }
		await("the timer runs") { it.sleepTimer?.minutes == 15 }
		onMain { client.cancelSleepTimer() }
		await("the timer is off") { it.sleepTimer == null }
	}

	/** As after an update of Monjaro Music: the old connection never comes back, a new one is made. */
	@Test
	fun aNewConnectionStartsNoMusicUntilAsked() {
		await("the position moves") { it.position > 1500 }
		shell("am force-stop ${MonjaroMusic.PACKAGE}")
		await("the connection is lost") { it == PlayerState() }
		await("connected again") { it.track.path == tracks[0] }
		SystemClock.sleep(SETTLE_MILLIS)
		assertTrue("Nobody asked to play", !client.state.playing)

		onMain { client.play() }
		await("plays on from where it was") { it.playing && it.position > 1000 }
	}

	private fun silence(name: String): File {
		val data = SECONDS * SAMPLE_RATE
		val bytes = ByteBuffer.allocate(WAV_HEADER + data).order(ByteOrder.LITTLE_ENDIAN).apply {
			put("RIFF".toByteArray()).putInt(WAV_HEADER - 8 + data).put("WAVEfmt ".toByteArray()).putInt(16)
			putShort(1).putShort(1).putInt(SAMPLE_RATE).putInt(SAMPLE_RATE).putShort(1).putShort(8)
			put("data".toByteArray()).putInt(data)
			while (hasRemaining()) put(SILENCE)
		}
		return File(instrumentation.context.getExternalFilesDir("music"), name).apply { writeBytes(bytes.array()) }
	}

	private fun await(what: String, condition: (PlayerState) -> Boolean) = await(what, { client.state }, condition)

	private companion object {
		const val SECONDS = 60
		const val SAMPLE_RATE = 8000
		const val WAV_HEADER = 44
		const val SILENCE: Byte = -128 // 8-bit samples are unsigned

		const val SETTLE_MILLIS = 1500L
	}
}
