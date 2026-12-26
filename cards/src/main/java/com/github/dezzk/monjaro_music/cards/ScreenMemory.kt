package com.github.dezzk.monjaro_music.cards

import java.io.File

/** What one music screen remembers between launches. The app that shows the screen keeps it. */
interface ScreenMemory {
	/** The folder the library shows. */
	var directory: File

	/** The radio is open in place of the music. */
	var radioShown: Boolean
}
