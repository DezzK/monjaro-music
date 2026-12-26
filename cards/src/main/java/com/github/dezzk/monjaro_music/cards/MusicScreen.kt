package com.github.dezzk.monjaro_music.cards

import android.os.Bundle
import com.github.dezzk.monjaro_music.api.Player
import com.github.dezzk.monjaro_music.api.RadioTuner
import com.github.dezzk.monjaro_music.cards.databinding.MusicScreenBinding
import com.github.dezzk.monjaro_music.cards.library.DeleteDialog
import com.github.dezzk.monjaro_music.cards.library.LibraryController
import com.github.dezzk.monjaro_music.cards.library.LibraryMode
import com.github.dezzk.monjaro_music.cards.player.MiniPlayer
import com.github.dezzk.monjaro_music.cards.player.NowPlayingController
import com.github.dezzk.monjaro_music.cards.radio.RadioScreen

/**
 * The whole music window: two cards side by side, what plays and the library, laid out for the room
 * there is (see [WindowLayout]). In the narrow part of a split they take turns. In their place the
 * window can show the radio, see [ScreenSwitcher] and [RadioScreen].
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
	memory: ScreenMemory,
) {
	private val screens = ScreenSwitcher(binding.musicCards, binding.radioCards, player, radio, memory)

	private val library: LibraryController = LibraryController(
		binding.library, DeleteDialog(binding.deleteDialog), layout.compactLibrary, player, memory,
		object : LibraryController.Host {
			override fun onModeChanged(mode: LibraryMode) {
				nowPlaying.showOpenMode(mode)
				cards.onLibraryModeChanged(mode)
			}

			override fun panelsCloseToPlayer() = cards.panelsCloseToPlayer()
			override fun showPlayer() = cards.showPlayer()
			override val radioAvailable = radio != null
			override fun openRadio() = screens.showRadio()
		},
	)

	private val cards: CardSwitcher =
		CardSwitcher(layout, binding.nowPlaying.root, binding.nowPlaying.openLibrary, binding.library.root, library)

	private val nowPlaying: NowPlayingController = NowPlayingController(binding.nowPlaying, player, object : NowPlayingController.Navigator {
		override fun openCover() = cards.openFromPlayer { library.openCover() }
		override fun openChapters() = cards.openFromPlayer { library.openChapters() }
		override fun openQueue() = cards.openFromPlayer { library.openQueue() }
	})

	private val miniPlayer = if (layout.oneCard) MiniPlayer(binding.library.miniPlayer, player) { cards.showPlayer() } else null
	private val radioScreen = radio?.let { RadioScreen(binding, layout, it) { screens.showMusic() } }

	/** [saved] is what [saveState] kept over a recreation, as at every day/night switch. */
	fun initialize(saved: Bundle?) {
		nowPlaying.initialize()
		library.initialize()
		cards.initialize(libraryOpen = saved?.getBoolean(KEY_LIBRARY_OPEN) == true)
		miniPlayer?.initialize()
		radioScreen?.initialize(saved)
		screens.initialize()
	}

	fun saveState(outState: Bundle) {
		outState.putBoolean(KEY_LIBRARY_OPEN, cards.keepsLibraryOpen)
		radioScreen?.saveState(outState)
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
		nowPlaying.release()
		library.release()
		miniPlayer?.release()
		radioScreen?.release()
	}

	private companion object {
		const val KEY_LIBRARY_OPEN = "libraryOpen"
	}
}
