package com.github.dezzk.monjaro_music.api

import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry

// What the device tests do to the clients and to the installed app.

private const val TIMEOUT_MILLIS = 8_000L
private const val POLL_MILLIS = 50L

internal fun shell(command: String) {
	// The command has finished once its output ends.
	ParcelFileDescriptor.AutoCloseInputStream(InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)).use { it.readBytes() }
}

/** The clients live on the main thread. */
internal fun onMain(action: () -> Unit) = InstrumentationRegistry.getInstrumentation().runOnMainSync(action)

/** Waits until [state] is what [condition] says, and fails with [what] and the last state if it never is. */
internal fun <T> await(what: String, state: () -> T, condition: (T) -> Boolean) {
	val deadline = SystemClock.uptimeMillis() + TIMEOUT_MILLIS
	while (SystemClock.uptimeMillis() < deadline) {
		var met = false
		onMain { met = condition(state()) }
		if (met) return
		SystemClock.sleep(POLL_MILLIS)
	}
	throw AssertionError("Timed out: $what; ${state().toString().take(500)}")
}
