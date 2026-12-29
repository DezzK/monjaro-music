package com.github.dezzk.monjaro_music.cards

import android.view.View
import android.view.ViewGroup
import com.github.dezzk.monjaro_music.cards.library.LibraryController
import com.github.dezzk.monjaro_music.cards.library.LibraryMode

/**
 * Whether the library shows where it opens on demand. In the narrow part of a split only one card
 * fits: the player, or the library with the mini player under it. In an expanding layout the library
 * opens beside the player. Elsewhere both cards stay side by side and this passes Back on to the
 * library.
 *
 * A panel the player opened (queue, chapters, cover) closes back to the player; the library the
 * user opened with its button steps back through its folders first.
 */
class CardSwitcher(
	private val layout: WindowLayout,
	private val player: View,
	private val libraryButton: View,
	private val library: View,
	private val libraryController: LibraryController,
	private val onLibraryShown: () -> Unit,
) {
	var libraryShown = false
		private set
	private var openedFromPlayer = false

	/**
	 * The library the user opened with its button stays open when the activity is recreated, as
	 * at every day/night switch, or when the screen remembers it. A panel the player opened does not:
	 * the library comes back on its folder.
	 */
	val keepsLibraryOpen: Boolean get() = libraryShown && !openedFromPlayer

	fun initialize(libraryOpen: Boolean) {
		if (!layout.listOnDemand) return

		if (layout.oneCard) {
			player.layoutParams.width = ViewGroup.LayoutParams.MATCH_PARENT
			(library.layoutParams as ViewGroup.MarginLayoutParams).marginStart = 0
		}
		libraryButton.visibility = View.VISIBLE
		libraryButton.setOnClickListener {
			// Beside an open library the button closes it; from a panel it leads to the folder first.
			if (libraryShown && !openedFromPlayer) showPlayer() else showLibrary()
		}
		show(library = libraryOpen)
	}

	/** Opens the library on its folder. */
	fun showLibrary() {
		if (!layout.listOnDemand) return
		libraryController.refreshDrives()
		if (openedFromPlayer) libraryController.showFolder()
		openedFromPlayer = false
		show(library = true)
	}

	/** The player asks the library for a panel; [open] opens it, if there is one to show. */
	fun openFromPlayer(open: () -> Unit) {
		val panelWasOpen = libraryController.mode != LibraryMode.FOLDER
		// Set before opening: the panel asks where it will close to as it opens.
		openedFromPlayer = layout.listOnDemand
		open()
		if (!layout.listOnDemand) return
		if (libraryController.mode != LibraryMode.FOLDER) {
			show(library = true)
			return
		}
		openedFromPlayer = false
		// The button of an open panel closes it, and the library with it.
		if (panelWasOpen) showPlayer()
	}

	fun showPlayer() {
		if (!layout.listOnDemand) return
		openedFromPlayer = false
		show(library = false)
		// Hidden behind the player the library rests on its folder, so the player's controls open
		// their panels rather than close one nobody sees.
		libraryController.showFolder()
	}

	/** Back on its folder by any way, the library no longer leads back to the player. */
	fun onLibraryModeChanged(mode: LibraryMode) {
		if (mode == LibraryMode.FOLDER) openedFromPlayer = false
	}

	/** A panel the player opened closes back to it. */
	fun panelsCloseToPlayer(): Boolean = layout.listOnDemand && openedFromPlayer

	/** Back: false when there is nowhere left to go and the app should leave. */
	fun onBack(): Boolean {
		if (!layout.listOnDemand) return libraryController.onBack()
		if (!libraryShown) return false
		if (!libraryController.onBack()) showPlayer()
		return true
	}

	private fun show(library: Boolean) {
		libraryShown = library
		player.visibility = if (library && layout.oneCard) View.GONE else View.VISIBLE
		this.library.visibility = if (library) View.VISIBLE else View.GONE
		onLibraryShown()
	}
}
