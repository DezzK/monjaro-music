package com.github.dezzk.monjaro_music.app.main

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.github.dezzk.monjaro_music.R
import com.github.dezzk.monjaro_music.api.MultimediaApp
import com.github.dezzk.monjaro_music.app.MusicApp
import com.github.dezzk.monjaro_music.app.player.PlaybackService
import com.github.dezzk.monjaro_music.app.widget.WidgetListPage
import com.github.dezzk.monjaro_music.cards.MusicScreen
import com.github.dezzk.monjaro_music.cards.WindowLayout
import com.github.dezzk.monjaro_music.databinding.MainFragmentBinding

/**
 * The app's window: the music screen once the app may read the drives, and the request for that
 * permission until then.
 */
class MainFragment : Fragment() {

	private var _binding: MainFragmentBinding? = null
	private val binding get() = _binding!!

	private var screen: MusicScreen? = null
	private var widgetList: WidgetListPage? = null
	// Asked for before there was a screen to open it on.
	private var listWanted = false

	private lateinit var permissionRequest: ActivityResultLauncher<Array<String>>
	private lateinit var manageStorageRequest: ActivityResultLauncher<Intent>

	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)

		permissionRequest = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { initialize() }
		// Android 11+ grants all-files access on a settings screen instead of a dialog.
		manageStorageRequest = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { initialize() }

		requireActivity().onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
			override fun handleOnBackPressed() {
				if (screen?.onBack() != true) requireActivity().moveTaskToBack(true)
			}
		})
	}

	override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
		_binding = MainFragmentBinding.inflate(inflater, container, false)
		fitSystemPanels(binding.music.windowContent, requireActivity())
		binding.permission.grantPermission.setOnClickListener { requestStoragePermission() }
		initialize(savedInstanceState)
		return binding.root
	}

	override fun onSaveInstanceState(outState: Bundle) {
		super.onSaveInstanceState(outState)
		screen?.saveState(outState)
	}

	override fun onStart() {
		super.onStart()
		// The system may have refused to let the player run in the foreground while no window showed.
		if (screen != null) PlaybackService.start(requireContext())
	}

	override fun onResume() {
		super.onResume()
		screen?.startVolumePolling()
		// A widget may have been set up, added or removed meanwhile.
		widgetList?.refresh()
	}

	override fun onPause() {
		super.onPause()
		screen?.stopVolumePolling()
	}

	override fun onDestroyView() {
		screen?.release()
		screen = null
		widgetList = null
		_binding = null
		super.onDestroyView()
	}

	/** Shows the library, or the stations while the radio is on. */
	fun openList() {
		screen?.openList()
		listWanted = screen == null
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
		if (screen != null) return

		val app = MusicApp.of(requireContext())
		// Before the cards are drawn, so they show the music that is about to go on as playing.
		app.player.restore()

		val radio = if (MultimediaApp.hasRadio(app)) app.radio else null
		widgetList = if (app.widgets.available) WidgetListPage(requireActivity(), app.widgets) else null
		val screen = MusicScreen(view.music, WindowLayout.of(resources.configuration), app.player, radio, app.saved, settingsPage = widgetList)
		this.screen = screen
		screen.initialize(saved)
		if (listWanted) openList()
		if (isResumed) screen.startVolumePolling()
	}

	companion object {
		fun newInstance() = MainFragment()

		// Before Android 11 deleting tracks needs the write permission as well; from 11 on all-files
		// access covers both.
		private val DISK_PERMISSIONS = arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE)
	}
}
