package com.github.dezzk.monjaro_music.cards

import android.content.SharedPreferences
import com.github.dezzk.monjaro_music.files.ExplorerFile
import java.io.File

/** What one music screen remembers between launches. The app that shows the screen keeps it. */
interface ScreenMemory {
	/** The folder the user opened last, or the internal storage while that folder cannot be reached. */
	var directory: File

	/** The radio is open in place of the music. */
	var radioShown: Boolean
}

/** Keeps it in the app's [preferences]. */
class StoredScreenMemory(private val preferences: SharedPreferences) : ScreenMemory {

	override var directory: File
		get() {
			val savedPath = preferences.getString(DIRECTORY, null) ?: ExplorerFile.ROOT
			val savedFile = File(savedPath)
			return if (savedFile.exists()) savedFile else File(ExplorerFile.ROOT) // the saved folder may be gone, or its drive unplugged
		}
		set(value) = preferences.edit().putString(DIRECTORY, value.absolutePath).apply()

	override var radioShown: Boolean
		get() = preferences.getBoolean(RADIO_SHOWN, false)
		set(value) = preferences.edit().putBoolean(RADIO_SHOWN, value).apply()

	private companion object {
		const val DIRECTORY = "CurrentDirectory"
		const val RADIO_SHOWN = "RadioShown"
	}
}
