package com.github.dezzk.monjaro_music.app.widget

import android.content.Intent
import android.net.Uri
import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Tap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** On a device for the sake of [Uri]. */
class WidgetCommandTest {

	private val commands = WidgetButton.entries.map(WidgetCommand::Press) +
		(0 until WidgetCommand.SEEK_STEPS).map(WidgetCommand::Seek) +
		Tap.entries.flatMap { listOf(WidgetCommand.Open(it), WidgetCommand.Open(it, byButton = true)) } +
		WidgetCommand.PlayTrack("/storage/emulated/0/Music/100% #1 / What?.mp3") +
		WidgetCommand.PlayChapter(90_000L) +
		WidgetCommand.PlayStation(101_800)

	@Test
	fun addressTellsTheWidgetAndTheCommand() {
		for (command in commands) assertEquals(7 to command, WidgetCommand.of(Intent().setData(command.address(7))))
	}

	/** The system would give one pending intent to two commands with the same address. */
	@Test
	fun addressesDiffer() {
		val addresses = commands.map { it.address(7) } + commands.map { it.address(8) }
		assertEquals(addresses.size, addresses.toSet().size)
	}

	@Test
	fun othersAreIgnored() {
		assertNull(WidgetCommand.of(Intent()))
		for (address in listOf("https://7/press/PLAY", "widget://x/press/PLAY", "widget://7/press/NO", "widget://7/seek/x", "widget://7/press", "widget:7"))
			assertNull(address, WidgetCommand.of(Intent().setData(Uri.parse(address))))
	}
}
