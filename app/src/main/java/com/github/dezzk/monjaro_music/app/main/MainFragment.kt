package com.github.dezzk.monjaro_music.app.main

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.Display
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.github.dezzk.monjaro_music.R
import com.github.dezzk.monjaro_music.app.library.DeleteDialog
import com.github.dezzk.monjaro_music.app.library.LibraryController
import com.github.dezzk.monjaro_music.app.library.LibraryMode
import com.github.dezzk.monjaro_music.app.player.MiniPlayer
import com.github.dezzk.monjaro_music.app.player.NowPlayingController
import com.github.dezzk.monjaro_music.app.player.PlaybackManager
import com.github.dezzk.monjaro_music.app.radio.RadioScreen
import com.github.dezzk.monjaro_music.core.evt.EventBus
import com.github.dezzk.monjaro_music.data.EventSource
import com.github.dezzk.monjaro_music.data.EventType
import com.github.dezzk.monjaro_music.data.State
import com.github.dezzk.monjaro_music.data.SystemEvent
import com.github.dezzk.monjaro_music.databinding.MainFragmentBinding
import com.github.dezzk.monjaro_music.radio.Radio

/**
 * Two cards side by side, what plays and the library, sized to the window: see [WindowLayout].
 * In the narrow part of a split they take turns. In their place the window can show the radio,
 * see [ScreenSwitcher] and [RadioScreen].
 */
class MainFragment : Fragment() {

	private var _binding: MainFragmentBinding? = null
	private val binding get() = _binding!!

	private var nowPlaying: NowPlayingController? = null
	private var library: LibraryController? = null
	private var cards: CardSwitcher? = null
	private var miniPlayer: MiniPlayer? = null
	private var screens: ScreenSwitcher? = null
	private var radio: RadioScreen? = null

	private lateinit var permissionRequest: ActivityResultLauncher<Array<String>>
	private lateinit var manageStorageRequest: ActivityResultLauncher<Intent>

	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)

		permissionRequest = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { initialize() }
		// Android 11+ grants all-files access on a settings screen instead of a dialog.
		manageStorageRequest = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { initialize() }

		requireActivity().onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
			override fun handleOnBackPressed() {
				val handled = if (screens?.radioShown == true) radio?.onBack() else cards?.onBack()
				if (handled != true) requireActivity().moveTaskToBack(true)
			}
		})
	}

	override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
		_binding = MainFragmentBinding.inflate(inflater, container, false)
		applyPassengerInset()
		binding.permission.grantPermission.setOnClickListener { requestStoragePermission() }
		initialize(savedInstanceState)
		return binding.root
	}

	override fun onSaveInstanceState(outState: Bundle) {
		super.onSaveInstanceState(outState)
		outState.putBoolean(KEY_LIBRARY_OPEN, cards?.keepsLibraryOpen == true)
		radio?.saveState(outState)
	}

	override fun onStart() {
		super.onStart()
		EventBus.send(SystemEvent(EventSource.FRAGMENT, EventType.APP_FOREGROUNDED))
	}

	override fun onResume() {
		super.onResume()
		nowPlaying?.startVolumePolling()
		radio?.startVolumePolling()
	}

	override fun onPause() {
		super.onPause()
		nowPlaying?.stopVolumePolling()
		radio?.stopVolumePolling()
	}

	override fun onDestroyView() {
		nowPlaying?.release()
		library?.release()
		miniPlayer?.release()
		radio?.release()
		nowPlaying = null
		library = null
		cards = null
		miniPlayer = null
		screens = null
		radio = null
		_binding = null
		super.onDestroyView()
	}

	// On the passenger screen the system panel sits on the right and covers the window's edge.
	private fun applyPassengerInset() {
		@Suppress("DEPRECATION")
		val displayId = requireActivity().windowManager.defaultDisplay.displayId
		if (displayId == Display.DEFAULT_DISPLAY) return

		val content = binding.windowContent
		val overlap = resources.getDimensionPixelSize(R.dimen.passengerPanelOverlap)
		content.setPadding(content.paddingLeft, content.paddingTop, content.paddingRight + overlap, content.paddingBottom)
	}

	private fun hasStoragePermission(): Boolean =
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Environment.isExternalStorageManager()
		else DISK_PERMISSIONS.all { ContextCompat.checkSelfPermission(requireContext(), it) == PackageManager.PERMISSION_GRANTED }

	private fun requestStoragePermission() {
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
			val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
				data = Uri.parse("package:${requireContext().packageName}")
			}
			manageStorageRequest.launch(intent)
		} else {
			permissionRequest.launch(DISK_PERMISSIONS)
		}
	}

	/** [saved] is the state the screen kept over a recreation, as at every day/night switch. */
	private fun initialize(saved: Bundle? = null) {
		val view = _binding ?: return
		if (!hasStoragePermission()) {
			view.permission.root.visibility = View.VISIBLE
			return
		}
		view.permission.root.visibility = View.GONE
		if (library != null) return

		val layout = WindowLayout.of(resources.configuration)
		val radioAvailable = Radio.isInstalled(requireContext())
		val screenSwitcher = ScreenSwitcher(view.musicScreen, view.radioScreen, radioAvailable)
		val deleteDialog = DeleteDialog(view.deleteDialog)
		val libraryController = LibraryController(view.library, deleteDialog, layout.compactLibrary, object : LibraryController.Host {
			override fun onModeChanged(mode: LibraryMode) {
				nowPlaying?.showOpenMode(mode)
				cards?.onLibraryModeChanged(mode)
			}

			override fun panelsCloseToPlayer() = cards?.panelsCloseToPlayer() == true

			override fun showPlayer() {
				cards?.showPlayer()
			}

			override val radioAvailable = radioAvailable

			override fun openRadio() = screenSwitcher.showRadio()
		})
		val cardSwitcher = CardSwitcher(layout, view.nowPlaying.root, view.nowPlaying.openLibrary, view.library.root, libraryController)
		val nowPlayingController = NowPlayingController(view.nowPlaying, object : NowPlayingController.Navigator {
			override fun openCover() = cardSwitcher.openFromPlayer { libraryController.openCover() }
			override fun openChapters() = cardSwitcher.openFromPlayer { libraryController.openChapters() }
			override fun openQueue() = cardSwitcher.openFromPlayer { libraryController.openQueue() }
		})
		library = libraryController
		nowPlaying = nowPlayingController
		cards = cardSwitcher
		screens = screenSwitcher
		if (radioAvailable) radio = RadioScreen(view, layout) { screenSwitcher.showMusic() }
		if (layout.oneCard) miniPlayer = MiniPlayer(view.library.miniPlayer) { cardSwitcher.showPlayer() }
		nowPlayingController.initialize()
		libraryController.initialize()
		cardSwitcher.initialize(libraryOpen = saved?.getBoolean(KEY_LIBRARY_OPEN) == true)
		miniPlayer?.initialize()
		radio?.initialize(saved)
		screenSwitcher.initialize()
		if (isResumed) {
			nowPlayingController.startVolumePolling()
			radio?.startVolumePolling()
		}

		ContextCompat.startForegroundService(requireActivity(), Intent(requireActivity(), PlaybackManager::class.java))

		// The service restores the last track from the saved state when it hears this.
		if (State.Track.exists) EventBus.send(SystemEvent(EventSource.FRAGMENT, EventType.METADATA_UPDATE))
	}

	companion object {
		fun newInstance() = MainFragment()

		private const val KEY_LIBRARY_OPEN = "libraryOpen"

		// Before Android 11 deleting tracks needs the write permission as well; from 11 on all-files
		// access covers both.
		private val DISK_PERMISSIONS = arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE)
	}
}
