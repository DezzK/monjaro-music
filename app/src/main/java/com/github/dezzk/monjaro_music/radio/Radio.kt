package com.github.dezzk.monjaro_music.radio

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.media.AudioManager
import android.os.IBinder
import android.util.Log
import com.github.dezzk.monjaro_music.app.player.AudioFocusHandler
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
	private var checkingPlay = false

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

	/**
	 * Plays what the tuner is on; with nothing tuned yet, switches to FM, which plays too. If the
	 * service has not reported a start a second later, nudges the audio focus and asks once more.
	 */
	fun play() {
		if (state.connection != RadioState.Connection.CONNECTED) {
			playWhenConnected = true
			return
		}
		sendPlay()
		cancelPlayRetry()
		Moirai.MAIN.postDelayed(confirmPlay, PLAY_CONFIRM_MILLIS)
	}

	fun pause() {
		playWhenConnected = false
		cancelPlayRetry()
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
			component = ComponentName(MultimediaApp.PACKAGE, LAUNCHER_ACTIVITY)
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

	private fun serviceIntent() = Intent().setComponent(ComponentName(MultimediaApp.PACKAGE, SERVICE))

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

	// Playing

	private fun sendPlay() {
		val tuned = state.tuned != null
		command { if (tuned) play() else switchToFm() }
	}

	private fun cancelPlayRetry() {
		Moirai.MAIN.removeCallbacks(confirmPlay)
		Moirai.MAIN.removeCallbacks(playAgain)
	}

	private val confirmPlay = Runnable {
		if (!state.stopped) return@Runnable
		if (nudgeAudioFocus()) Moirai.MAIN.postDelayed(playAgain, NUDGE_SETTLE_MILLIS)
	}

	private val playAgain = Runnable {
		if (state.stopped) sendPlay()
	}

	/**
	 * Takes the audio focus the way the player does and gives it straight back. After a phone call
	 * the service can stay sure that it lost the focus for a while and turn every play down; losing
	 * the focus for good clears that. Not while the audio mode is a call's: the radio must not cut
	 * into one.
	 */
	private fun nudgeAudioFocus(): Boolean {
		val context = context ?: return false
		val audio = context.getSystemService(AudioManager::class.java)
		if (audio.mode != AudioManager.MODE_NORMAL) return false
		val focus = AudioFocusHandler(AudioManager.OnAudioFocusChangeListener { }, context)
		val granted = focus.request() == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
		focus.abandon()
		Log.i(TAG, "The radio did not start; nudged the audio focus, granted: $granted")
		return granted
	}

	/**
	 * While the radio plays, asks the service now and then whether it still does: a phone call can
	 * silence it without a report. See [RadioState.withPlayingAnswer].
	 */
	private fun checkPlayingLater() {
		if (checkingPlay || state.connection != RadioState.Connection.CONNECTED || !state.playing) return
		checkingPlay = true
		Moirai.MAIN.postDelayed(playCheck, PLAY_CHECK_MILLIS)
	}

	private val playCheck = Runnable {
		checkingPlay = false
		val proxy = service ?: return@Runnable
		if (!state.playing) return@Runnable
		val askedAt = state.playReports
		Moirai.BG.post {
			val playing = try {
				proxy.isPlaying()
			} catch (e: Exception) {
				Log.w(TAG, "The radio service failed to say whether it plays", e)
				true // no answer: the reports stand
			}
			Moirai.MAIN.post {
				if (service !== proxy) return@post // connected again since
				val next = state.withPlayingAnswer(playing, askedAt)
				if (next !== state) update(next) else checkPlayingLater()
			}
		}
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
		checkPlayingLater()
		listeners.toList().forEach { it.onRadioChanged(next) }
	}

	private val listener = object : RadioListenerBinder() {
		override fun onStationListChanged(stations: List<RadioStation>) = onMain { update(state.withStations(stations)) }
		override fun onFavoritesChanged(favorites: List<RadioStation>) = onMain { update(state.copy(favorites = favorites)) }
		override fun onStationChanged(station: RadioStation) = onMain { update(state.withStation(station)) }
		override fun onPlay() = onMain { update(state.withPlaying(true)) }
		override fun onPause() = onMain { update(state.withPlaying(false)) }
		override fun onAnnouncementShown(text: String) = onMain { update(state.copy(announcement = text)) }
		override fun onAnnouncementClosed() = onMain { update(state.copy(announcement = null)) }
		override fun onScanChanged(scanning: Boolean) = onMain { update(state.copy(scanning = scanning)) }

		private fun onMain(apply: () -> Unit) {
			Moirai.MAIN.post(apply)
		}
	}

	private const val TAG = "Radio"

	private const val SERVICE = "com.tethys.radio.service.RadioAppService"
	private const val LAUNCHER_ACTIVITY = "com.tethys.media.WelcomeActivity"
	// The multimedia app's launcher picks its screen by this extra; the key is spelled as it spells it.
	private const val EXTRA_START_APP = "START_APP_KAY"
	private const val START_FM = "radio_fm"
	private const val START_AM = "radio_am"

	private const val CONNECT_TIMEOUT_MILLIS = 5_000L
	// The service reports a start within a few hundred milliseconds of a play that works.
	private const val PLAY_CONFIRM_MILLIS = 1_000L
	// The service hears that it lost the focus a moment after the nudge.
	private const val NUDGE_SETTLE_MILLIS = 500L
	// Often enough that a radio a call silenced shows as stopped before the call is over.
	private const val PLAY_CHECK_MILLIS = 2_000L
	// The head unit's own radio screen waits as long for a refreshed list.
	private const val REFRESH_TIMEOUT_MILLIS = 10_000L
}
