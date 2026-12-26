package com.github.dezzk.monjaro_music.api

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/** Reaches the radio through an installed Monjaro Music, see [PlayerClientTest]. An emulator has no radio. */
@RunWith(AndroidJUnit4::class)
class RadioClientTest {

	private val context = InstrumentationRegistry.getInstrumentation().context
	private val client = RadioClient(context)

	@After
	fun disconnect() = onMain { client.stop() }

	/** A screen that opens on the radio asks for it before the connection is there to carry the request. */
	@Test
	fun connectingReachesForTheRadio() {
		shell("am force-stop ${MonjaroMusic.PACKAGE}")
		onMain {
			client.start()
			client.connect()
		}
		val outcome = if (MultimediaApp.hasRadio(context)) RadioState.Connection.CONNECTED else RadioState.Connection.UNAVAILABLE
		await("the radio is $outcome", { client.state }) { it.connection == outcome }
	}
}
