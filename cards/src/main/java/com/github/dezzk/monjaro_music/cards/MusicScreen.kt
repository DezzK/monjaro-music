package com.github.dezzk.monjaro_music.cards

import android.os.Bundle
import com.github.dezzk.monjaro_music.api.Player
import com.github.dezzk.monjaro_music.api.RadioTuner
import com.github.dezzk.monjaro_music.cards.databinding.MusicScreenBinding
import com.github.dezzk.monjaro_music.cards.library.DeleteDialog
import com.github.dezzk.monjaro_music.cards.library.LibraryController
import com.github.dezzk.monjaro_music.cards.library.LibraryMode
import com.github.dezzk.monjaro_music.cards.library.SettingsPage
import com.github.dezzk.monjaro_music.cards.player.MiniPlayer
import com.github.dezzk.monjaro_music.cards.player.NowPlayingController
import com.github.dezzk.monjaro_music.cards.radio.RadioScreen

/**
 * The whole music window: two cards side by side, what plays and the library, laid out for the room
 * there is (see [WindowLayout]). In the narrow part of a split they take turns. In their place the
 * window can show the radio, see [ScreenSwitcher] and [RadioScreen].
 *
 * In an [expanding][WindowLayout.EXPANDING] layout the player stands alone until its library or the
 * radio's stations are opened beside it: [onListShown] tells the app around when to make room for the
 * list and when the room is free again, and [closeList] closes it from outside. The next launch finds
 * the list as it was left, see [ScreenMemory.listOpen].
 *
 * It draws any [player] and [radio]: the app's own, or the ones another app runs. The files it lists
 * itself, so the app around it needs access to them.
 */
class MusicScreen(
	private val binding: MusicScreenBinding,
	private val layout: WindowLayout,
	player: Player,
	/** Null when this head unit has no radio. */
	radio: RadioTuner?,
	private val memory: ScreenMemory,
	private val onListShown: (Boolean) -> Unit = {},
	/** What the app adds to the settings, if anything. */
	settingsPage: SettingsPage? = null,
) {
	private val listBesidePlayer = layout == WindowLayout.EXPANDING

	private val screens = ScreenSwitcher(binding.musicCards, binding.radioCards, player, radio, ::carryList)

	private val library: LibraryController = LibraryController(
		binding.library, DeleteDialog(binding.deleteDialog), layout.compactLibrary, player, memory, settingsPage,
		object : LibraryController.Host {
			override fun onModeChanged(mode: LibraryMode) {
				nowPlaying.showOpenMode(mode)
				cards.onLibraryModeChanged(mode)
				rememberList()
			}

			override fun panelsCloseToPlayer() = cards.panelsCloseToPlayer()
			override fun showPlayer() = cards.showPlayer()
			override val radioAvailable = radio != null
			override fun openRadio() = player.openRadio()
		},
	)

	private val cards: CardSwitcher =
		CardSwitcher(layout, binding.nowPlaying.root, binding.nowPlaying.openLibrary, binding.library.root, library, ::reportList)

	private val nowPlaying: NowPlayingController = NowPlayingController(binding.nowPlaying, player, object : NowPlayingController.Navigator {
		override fun openCover() = cards.openFromPlayer { library.openCover() }
		override fun openChapters() = cards.openFromPlayer { library.openChapters() }
		override fun openQueue() = cards.openFromPlayer { library.openQueue() }
	})

	private val miniPlayer = if (layout.oneCard) MiniPlayer(binding.library.miniPlayer, player) { cards.showPlayer() } else null
	private val radioScreen = radio?.let { RadioScreen(binding, layout, it, player::returnFromRadio, ::reportList) }

	/** A list opened on demand shows, the library or the stations. */
	private val listShown: Boolean get() = listShown(ofRadio = screens.radioShown)

	/** [saved] is what [saveState] kept over a recreation, as at every day/night switch. */
	fun initialize(saved: Bundle?) {
		// The lists are remembered anew as they come up, so how they were left is read before that.
		val libraryOpen = if (listBesidePlayer) memory.listOpen else saved?.getBoolean(KEY_LIBRARY_OPEN) == true
		val stationsOpen = if (listBesidePlayer) memory.listOpen else saved?.getBoolean(KEY_STATIONS_OPEN) == true
		nowPlaying.initialize()
		library.initialize()
		cards.initialize(libraryOpen)
		miniPlayer?.initialize()
		radioScreen?.initialize(saved, stationsOpen)
		screens.initialize()
		reportList()
	}

	fun saveState(outState: Bundle) {
		outState.putBoolean(KEY_LIBRARY_OPEN, cards.keepsLibraryOpen)
		outState.putBoolean(KEY_STATIONS_OPEN, radioScreen?.stationsShown == true)
		radioScreen?.saveState(outState)
	}

	/** Shows the list of what is on now: the library on its folder, or the radio's stations. */
	fun openList() {
		if (screens.radioShown) {
			radioScreen?.showStations(true)
		} else {
			library.showFolder()
			cards.showLibrary()
		}
	}

	/** Closes the list opened on demand, whichever shows. */
	fun closeList() {
		if (screens.radioShown) radioScreen?.showStations(false) else cards.showPlayer()
	}

	/** Steps back one level; false when there is nowhere to go and the app should leave. */
	fun onBack(): Boolean = if (screens.radioShown) radioScreen?.onBack() == true else cards.onBack()

	/** Call while the screen is visible: the volume can change behind its back. */
	fun startVolumePolling() {
		nowPlaying.startVolumePolling()
		radioScreen?.startVolumePolling()
	}

	fun stopVolumePolling() {
		nowPlaying.stopVolumePolling()
		radioScreen?.stopVolumePolling()
	}

	fun release() {
		screens.release()
		nowPlaying.release()
		library.release()
		miniPlayer?.release()
		radioScreen?.release()
	}

	private fun listShown(ofRadio: Boolean): Boolean =
		if (ofRadio) radioScreen?.stationsShown == true else cards.libraryShown

	/** Where a list opens beside the player, an open one stays open over a switch: the other screen's takes its place. */
	private fun carryList() {
		if (!listBesidePlayer) return
		val open = listShown(ofRadio = !screens.radioShown)
		when {
			screens.radioShown -> radioScreen?.showStations(open)
			open -> cards.showLibrary()
			else -> cards.showPlayer()
		}
	}

	private fun reportList() {
		rememberList()
		onListShown(listShown)
	}

	private fun rememberList() {
		if (!listBesidePlayer) return
		memory.listOpen = if (screens.radioShown) radioScreen?.stationsShown == true else cards.keepsLibraryOpen
	}

	private companion object {
		const val KEY_LIBRARY_OPEN = "libraryOpen"
		const val KEY_STATIONS_OPEN = "radioStationsShown"
	}
}
