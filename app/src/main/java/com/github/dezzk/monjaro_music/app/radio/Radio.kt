package com.github.dezzk.monjaro_music.app.radio

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.media.AudioManager
import android.os.IBinder
import android.util.Log
import com.github.dezzk.monjaro_music.api.MultimediaApp
import com.github.dezzk.monjaro_music.api.RadioBand
import com.github.dezzk.monjaro_music.api.RadioState
import com.github.dezzk.monjaro_music.api.RadioStation
import com.github.dezzk.monjaro_music.api.RadioTuner
import com.github.dezzk.monjaro_music.app.HeadUnit
import com.github.dezzk.monjaro_music.app.player.AudioFocusHandler
import com.github.dezzk.monjaro_music.files.Moirai

/**
 * The head unit's radio, run by its multimedia app: the app only sends commands, and the multimedia
 * app tunes, takes the audio focus and plays. Holds what is known about the radio and tells the
 * screens when it changes.
 *
 * Everything here runs on the main thread; the binder calls go out on [Moirai.BG].
 */
class Radio(private val context: Context) : RadioTuner {

	override var state = RadioState()
		private set

	private val listeners = mutableListOf<RadioTuner.Listener>()
	private var bound = false
	private var playWhenConnected = false
	private var checkingPlay = false

	/**
	 * The service's first "yes, it plays" is news only to a process that came up during a drive, while
	 * the radio may have been playing. Later every start comes as a report. And the multimedia app keeps
	 * what plays in a file and goes by it after a restart, so a radio that was on when the car was
	 * stopped says "yes" in silence, until something starts or stops it.
	 */
	private var yesCounts = !HeadUnit.justStarted()

	// Written on the main thread, read on the binder thread.
	@Volatile private var service: RadioServiceProxy? = null

	override fun addListener(listener: RadioTuner.Listener) {
		listeners.add(listener)
		listener.onRadioChanged(state)
	}

	override fun removeListener(listener: RadioTuner.Listener) {
		listeners.remove(listener)
	}

	override fun connect() {
		if (state.connection == RadioState.Connection.CONNECTING || state.connection == RadioState.Connection.CONNECTED) return
		bind()
	}

	override fun reconnect() {
		unbind()
		bind()
	}

	// Commands

	/** If the service has not reported a start a second later, nudges the audio focus and asks once more. */
	override fun play() {
		if (state.connection != RadioState.Connection.CONNECTED) {
			playWhenConnected = true
			return
		}
		sendPlay()
		cancelPlayRetry()
		Moirai.MAIN.postDelayed(confirmPlay, PLAY_CONFIRM_MILLIS)
	}

	override fun pause() {
		playWhenConnected = false
		cancelPlayRetry()
		command { pause() }
	}

	override fun seek(up: Boolean) {
		update(state.copy(seekUp = up))
		command { if (up) seekUp() else seekDown() }
	}

	override fun step(up: Boolean) = command { if (up) stepUp() else stepDown() }

	override fun switchBand(band: RadioBand) {
		if (band == state.band) return
		command {
			when (band) {
				RadioBand.FM -> switchToFm()
				RadioBand.AM -> switchToAm()
			}
		}
	}

	override fun tune(station: RadioStation) = command {
		when (station.band) {
			RadioBand.FM -> tuneToFm(station.frequency)
			RadioBand.AM -> tuneToAm(station.frequency)
			null -> Unit
		}
	}

	override fun refreshStations() {
		if (!state.canRefresh) return
		update(state.copy(refreshing = true))
		Moirai.MAIN.postDelayed(refreshTimeout, REFRESH_TIMEOUT_MILLIS)
		command { updateStationList() }
	}

	override fun stopScan() = command { stopScan() }

	/** The service answers with a new favorites list. */
	override fun toggleFavorite(station: RadioStation) {
		if (!state.canToggleFavorite(station)) return
		val current = state.isCurrent(station)
		when {
			state.isFavorite(station) -> command { removeFavorite(station) }
			// The service's own copy of the current station carries its radio text and logo.
			current -> command { addCurrentFavorite() }
			else -> command { addFavorite(station) }
		}
	}

	override fun cancelAnnouncement() {
		update(state.copy(announcement = null))
		command { cancelAnnouncement() }
	}

	// Connection

	private fun bind() {
		update(state.connecting())
		bound = try {
			context.bindService(Intent().setComponent(MultimediaApp.radioService), connection, Context.BIND_AUTO_CREATE)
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
			context.unbindService(connection)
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
		val audio = context.getSystemService(AudioManager::class.java)
		if (audio.mode != AudioManager.MODE_NORMAL) return false
		val focus = AudioFocusHandler(AudioManager.OnAudioFocusChangeListener { }, context)
		val granted = focus.request()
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
			val askedAt = state.playReports
			Moirai.BG.post { sync(proxy, askedAt) }
		}

		// The service's process died; the system restarts it and connects again.
		override fun onServiceDisconnected(name: ComponentName?) {
			service = null
			update(state.connecting())
			Moirai.MAIN.postDelayed(connectTimeout, CONNECT_TIMEOUT_MILLIS)
		}

		override fun onBindingDied(name: ComponentName?) = reconnect()
	}

	/**
	 * On the background thread: listen, then read what the service has now. The service never drops a
	 * listener that was registered from another process (it cannot match the binder again), so the
	 * app registers one listener per connection and never unregisters it.
	 */
	private fun sync(proxy: RadioServiceProxy, askedAt: Int) {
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
			val known = snapshot.copy(announcement = state.announcement, playing = state.playing, playReports = state.playReports)
			update(known.withPlayingAnswer(snapshot.playing, askedAt, yesCounts))
			yesCounts = false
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

	private companion object {
		const val TAG = "Radio"

		const val CONNECT_TIMEOUT_MILLIS = 5_000L
		// The service reports a start within a few hundred milliseconds of a play that works.
		const val PLAY_CONFIRM_MILLIS = 1_000L
		// The service hears that it lost the focus a moment after the nudge.
		const val NUDGE_SETTLE_MILLIS = 500L
		// Often enough that a radio a call silenced shows as stopped before the call is over.
		const val PLAY_CHECK_MILLIS = 2_000L
		// The head unit's own radio screen waits as long for a refreshed list.
		const val REFRESH_TIMEOUT_MILLIS = 10_000L
	}
}
