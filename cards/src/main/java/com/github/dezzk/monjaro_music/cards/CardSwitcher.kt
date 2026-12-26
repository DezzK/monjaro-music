package com.github.dezzk.monjaro_music.cards

import android.view.View
import android.view.ViewGroup
import com.github.dezzk.monjaro_music.cards.library.LibraryController
import com.github.dezzk.monjaro_music.cards.library.LibraryMode

/**
 * Which card shows in the narrow part of a split, where only one fits: the player, or the library
 * with the mini player under it. Elsewhere both cards stay side by side and this passes Back on to
 * the library.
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
) {
	private var libraryShown = false
	private var openedFromPlayer = false

	/**
	 * The library the user opened with its button stays open when the activity is recreated, as
	 * at every day/night switch. A panel the player opened does not: the library comes back on its folder.
	 */
	val keepsLibraryOpen: Boolean get() = libraryShown && !openedFromPlayer

	fun initialize(libraryOpen: Boolean) {
		if (!layout.oneCard) return

		player.layoutParams.width = ViewGroup.LayoutParams.MATCH_PARENT
		(library.layoutParams as ViewGroup.MarginLayoutParams).marginStart = 0
		libraryButton.visibility = View.VISIBLE
		libraryButton.setOnClickListener {
			openedFromPlayer = false
			show(library = true)
		}
		show(library = libraryOpen)
	}

	/** The player asks the library for a panel; [open] opens it, if there is one to show. */
	fun openFromPlayer(open: () -> Unit) {
		// Set before opening: the panel asks where it will close to as it opens.
		openedFromPlayer = layout.oneCard
		open()
		if (!layout.oneCard || libraryController.mode == LibraryMode.FOLDER) {
			openedFromPlayer = false
			return
		}
		show(library = true)
	}

	fun showPlayer() {
		if (!layout.oneCard) return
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
	fun panelsCloseToPlayer(): Boolean = layout.oneCard && openedFromPlayer

	/** Back: false when there is nowhere left to go and the app should leave. */
	fun onBack(): Boolean {
		if (!layout.oneCard) return libraryController.onBack()
		if (!libraryShown) return false
		if (!libraryController.onBack()) showPlayer()
		return true
	}

	private fun show(library: Boolean) {
		libraryShown = library
		player.visibility = if (library) View.GONE else View.VISIBLE
		this.library.visibility = if (library) View.VISIBLE else View.GONE
	}
}
