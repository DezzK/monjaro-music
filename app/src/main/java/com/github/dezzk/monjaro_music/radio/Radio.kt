package com.github.dezzk.monjaro_music.radio

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import android.util.Log
import com.github.dezzk.monjaro_music.core.Moirai

/**
 * The head unit's radio, run by its multimedia app: the app only sends commands, and the multimedia
 * app tunes, takes the audio focus and plays. Holds what is known about the radio and tells the
 * screens when it changes.
 *
 * Everything here runs on the main thread; the binder calls go out on [Moirai.BG].
 */
object Radio {

	fun interface Listener {
		fun onRadioChanged(state: RadioState)
	}

	enum class FavoriteResult { ADDED, REMOVED, FULL }

	var state = RadioState()
		private set

	private val listeners = mutableListOf<Listener>()
	private var context: Context? = null
	private var bound = false
	private var playWhenConnected = false

	// Written on the main thread, read on the binder thread.
	@Volatile private var service: RadioServiceProxy? = null

	/** The service is on this head unit. */
	fun isInstalled(context: Context): Boolean = context.packageManager.resolveService(serviceIntent(), 0) != null

	fun addListener(listener: Listener) {
		listeners.add(listener)
		listener.onRadioChanged(state)
	}

	fun removeListener(listener: Listener) {
		listeners.remove(listener)
	}

	/** Binds to the service unless it is bound or on its way; after a failure this tries again. */
	fun connect(context: Context) {
		this.context = context.applicationContext
		if (state.connection == RadioState.Connection.CONNECTING || state.connection == RadioState.Connection.CONNECTED) return
		bind()
	}

	fun reconnect() {
		unbind()
		bind()
	}

	// Commands

	/** Plays what the tuner is on; with nothing tuned yet, switches to FM, which plays too. */
	fun play() {
		if (state.connection != RadioState.Connection.CONNECTED) {
			playWhenConnected = true
			return
		}
		val tuned = state.tuned != null
		command { if (tuned) play() else switchToFm() }
	}

	fun pause() {
		playWhenConnected = false
		command { pause() }
	}

	fun togglePlay() = if (state.playing) pause() else play()

	/** Looks for the next station up or down the band; the service also starts playing. */
	fun seek(up: Boolean) {
		update(state.copy(seekUp = up))
		command { if (up) seekUp() else seekDown() }
	}

	/** Moves the tuner one band step, see [RadioBand.step]. */
	fun step(up: Boolean) = command { if (up) stepUp() else stepDown() }

	fun switchBand(band: RadioBand) {
		if (band == state.band) return
		command {
			when (band) {
				RadioBand.FM -> switchToFm()
				RadioBand.AM -> switchToAm()
			}
		}
	}

	fun tune(station: RadioStation) = command {
		when (station.band) {
			RadioBand.FM -> tuneToFm(station.frequency)
			RadioBand.AM -> tuneToAm(station.frequency)
			null -> Unit
		}
	}

	/** Asks the tuner for a fresh station list; [RadioState.refreshing] holds until it comes. */
	fun refreshStations() {
		if (!state.canRefresh) return
		update(state.copy(refreshing = true))
		Moirai.MAIN.postDelayed(refreshTimeout, REFRESH_TIMEOUT_MILLIS)
		command { updateStationList() }
	}

	fun stopScan() = command { stopScan() }

	/** The service answers with a new favorites list; [FavoriteResult.FULL] sends nothing. */
	fun toggleFavorite(station: RadioStation): FavoriteResult {
		val current = state.isCurrent(station)
		return when {
			state.isFavorite(station) -> {
				command { removeFavorite(station) }
				FavoriteResult.REMOVED
			}
			state.favoritesFull -> FavoriteResult.FULL
			else -> {
				// The service's own copy of the current station carries its radio text and logo.
				command { if (current) addCurrentFavorite() else addFavorite(station) }
				FavoriteResult.ADDED
			}
		}
	}

	/** Ends a traffic or news announcement and goes back to the station. */
	fun cancelAnnouncement() {
		update(state.copy(announcement = null))
		command { cancelAnnouncement() }
	}

	/** Opens the head unit's own radio screen on the current band. */
	fun openNativeRadio(context: Context) {
		val intent = Intent().apply {
			component = ComponentName(PACKAGE, LAUNCHER_ACTIVITY)
			addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
			putExtra(EXTRA_START_APP, if (state.band == RadioBand.AM) START_AM else START_FM)
		}
		try {
			context.startActivity(intent)
		} catch (e: ActivityNotFoundException) {
			Log.w(TAG, "No radio screen to open", e)
		}
	}

	// Connection

	private fun serviceIntent() = Intent().setComponent(ComponentName(PACKAGE, SERVICE))

	private fun bind() {
		val context = context ?: return
		update(state.copy(connection = RadioState.Connection.CONNECTING))
		bound = try {
			context.bindService(serviceIntent(), connection, Context.BIND_AUTO_CREATE)
		} catch (e: SecurityException) {
			Log.w(TAG, "Not allowed to bind the radio service", e)
			false
		}
		if (bound) Moirai.MAIN.postDelayed(connectTimeout, CONNECT_TIMEOUT_MILLIS) else giveUp()
	}

	private fun unbind() {
		Moirai.MAIN.removeCallbacks(connectTimeout)
		service = null
		if (!bound) return
		bound = false
		try {
			context?.unbindService(connection)
		} catch (e: IllegalArgumentException) {
			Log.w(TAG, "The radio service was not bound", e)
		}
	}

	private fun giveUp() {
		unbind()
		playWhenConnected = false
		update(RadioState(connection = RadioState.Connection.UNAVAILABLE))
	}

	private val connectTimeout = Runnable {
		if (state.connection == RadioState.Connection.CONNECTING) giveUp()
	}

	private val refreshTimeout = Runnable {
		if (state.refreshing) update(state.copy(refreshing = false))
	}

	private val connection = object : ServiceConnection {
		override fun onServiceConnected(name: ComponentName?, binder: IBinder) {
			Moirai.MAIN.removeCallbacks(connectTimeout)
			val proxy = RadioServiceProxy(binder)
			service = proxy
			Moirai.BG.post { sync(proxy) }
		}

		// The service's process died; the system restarts it and connects again.
		override fun onServiceDisconnected(name: ComponentName?) {
			service = null
			update(state.copy(connection = RadioState.Connection.CONNECTING))
			Moirai.MAIN.postDelayed(connectTimeout, CONNECT_TIMEOUT_MILLIS)
		}

		override fun onBindingDied(name: ComponentName?) = reconnect()
	}

	/**
	 * On the background thread: listen, then read what the service has now. The service never drops a
	 * listener that was registered from another process (it cannot match the binder again), so the
	 * app registers one listener per connection and never unregisters it.
	 */
	private fun sync(proxy: RadioServiceProxy) {
		val snapshot = try {
			proxy.registerListener(listener)
			RadioState(
				connection = RadioState.Connection.CONNECTED,
				station = proxy.currentStation(),
				playing = proxy.isPlaying(),
				scanning = proxy.isScanning(),
				stations = proxy.stations(),
				favorites = proxy.favorites(),
			)
		} catch (e: Exception) {
			Log.w(TAG, "The radio service failed to answer", e)
			null
		}

		Moirai.MAIN.post {
			if (service !== proxy) return@post // connected again since
			if (snapshot == null) {
				giveUp()
				return@post
			}
			update(snapshot.copy(announcement = state.announcement))
			if (playWhenConnected) {
				playWhenConnected = false
				play()
			}
		}
	}

	private fun command(call: RadioServiceProxy.() -> Unit) {
		val proxy = service ?: return
		Moirai.BG.post {
			try {
				proxy.call()
			} catch (e: Exception) {
				Log.w(TAG, "A radio command failed", e)
			}
		}
	}

	private fun update(next: RadioState) {
		state = next
		listeners.toList().forEach { it.onRadioChanged(next) }
	}

	private val listener = object : RadioListenerBinder() {
		override fun onStationListChanged(stations: List<RadioStation>) = onMain { update(state.withStations(stations)) }
		override fun onFavoritesChanged(favorites: List<RadioStation>) = onMain { update(state.copy(favorites = favorites)) }
		override fun onStationChanged(station: RadioStation) = onMain { update(state.withStation(station)) }
		override fun onPlay() = onMain { update(state.copy(playing = true)) }
		override fun onPause() = onMain { update(state.copy(playing = false)) }
		override fun onAnnouncementShown(text: String) = onMain { update(state.copy(announcement = text)) }
		override fun onAnnouncementClosed() = onMain { update(state.copy(announcement = null)) }
		override fun onScanChanged(scanning: Boolean) = onMain { update(state.copy(scanning = scanning)) }

		private fun onMain(apply: () -> Unit) {
			Moirai.MAIN.post(apply)
		}
	}

	private const val TAG = "Radio"

	private const val PACKAGE = "com.ecarx.multimedia"
	private const val SERVICE = "com.tethys.radio.service.RadioAppService"
	private const val LAUNCHER_ACTIVITY = "com.tethys.media.WelcomeActivity"
	// The multimedia app's launcher picks its screen by this extra; the key is spelled as it spells it.
	private const val EXTRA_START_APP = "START_APP_KAY"
	private const val START_FM = "radio_fm"
	private const val START_AM = "radio_am"

	private const val CONNECT_TIMEOUT_MILLIS = 5_000L
	// The head unit's own radio screen waits as long for a refreshed list.
	private const val REFRESH_TIMEOUT_MILLIS = 10_000L
}
