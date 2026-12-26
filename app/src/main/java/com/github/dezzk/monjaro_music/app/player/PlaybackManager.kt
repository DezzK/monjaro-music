package com.github.dezzk.monjaro_music.app.player

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.audiofx.AudioEffect
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import com.github.dezzk.monjaro_music.core.Moirai
import com.github.dezzk.monjaro_music.core.evt.EventBus
import com.github.dezzk.monjaro_music.core.ext.currentPositionSafe
import com.github.dezzk.monjaro_music.core.ext.isPlayingSafe
import com.github.dezzk.monjaro_music.core.ext.playPause
import com.github.dezzk.monjaro_music.core.ext.prepareSource
import com.github.dezzk.monjaro_music.core.ext.unregisterReceiverSafe
import com.github.dezzk.monjaro_music.data.EventSource
import com.github.dezzk.monjaro_music.data.EventType
import com.github.dezzk.monjaro_music.data.State
import com.github.dezzk.monjaro_music.data.SystemEvent
import com.github.dezzk.monjaro_music.data.files.nextAfter
import com.github.dezzk.monjaro_music.data.files.previousFor
import com.github.dezzk.monjaro_music.radio.Radio


/**
 * Created by muhammad.mohsen on 11/3/2018.
 * A foreground service that's actually responsible for playing the music
 */

class PlaybackManager :
	Service(),
	EventBus.Subscriber,
	MediaPlayer.OnCompletionListener,
	AudioManager.OnAudioFocusChangeListener // audio focus loss
{
	private val player = MediaPlayer()
	private lateinit var audioFocusHandler: AudioFocusHandler
	private lateinit var notificationManager: MediaNotificationManager
	private lateinit var sessionManager: MediaSessionManager

	// headphone removal receiver
	private val noisyReceiver = object : BroadcastReceiver() {
		override fun onReceive(context: Context?, intent: Intent?) {
			if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) pauseUnasked()
		}
	}
	private val noisyIntentFilter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)

	// The radio has no media session, so the player hears the steering wheel even while the radio
	// plays; its start hands the keys over to the multimedia app that runs it.
	private val radioWatcher = Radio.Listener { State.mediaKeys.onRadioPlaying(it.playing) }

	// Ticks on the main thread, where all calls to the player are made. Asked for its position from
	// another thread while it loads the next track, the player reports an error, and the app would
	// take the track that starts right after for a failed one.
	private val seekTicker = object : Runnable {
		override fun run() {
			sendSingleSeekUpdate()
			Moirai.MAIN.postDelayed(this, SEEK_UPDATE_PERIOD)
		}
	}
	private var foregrounded = false

	// A player without a prepared file reports an arbitrary number as its position (the native
	// getter fails and leaves the value unset), so positions are only read while a file is loaded.
	private var sourceLoaded = false
	private val position: Int
		get() = if (sourceLoaded) player.currentPositionSafe else State.Track.seek

	override fun onCreate() {
		super.onCreate()

		registerSelf(this)
		EventBus.subscribe(this)
		State.initialize(applicationContext) // the initialization call in MainActivity.onCreate is not enough...Store shows exceptions

		player.apply {// initialize the media player
			setAudioAttributes(
				AudioAttributes.Builder()
					.setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
					.setUsage(AudioAttributes.USAGE_MEDIA)
					.build()
			)

			setWakeMode(applicationContext, PowerManager.PARTIAL_WAKE_LOCK) // acquire a wake lock so that the system won't shut us down
			setOnCompletionListener(this@PlaybackManager) // set up MediaPlayer event listeners
			// Returning true keeps the player from also reporting a completion.
			setOnErrorListener { _, _, _ ->
				stopAfterError()
				true
			}
		}

		audioFocusHandler = AudioFocusHandler(this, this) // audio focus loss
		if (Radio.isInstalled(this)) {
			Radio.connect(this)
			Radio.addListener(radioWatcher)
		}
		sessionManager = MediaSessionManager(applicationContext)
		notificationManager = MediaNotificationManager(applicationContext, sessionManager.token)

		// onStartCommand wouldn't have been called at the point when the METADATA_UPDATE event is dispatched to which the response would be to call restoreState
		// so a manual call is necessary
		restoreState(true)
	}

	override fun onDestroy() {
		sendSeekUpdates(false)
		player.release() // destroy the Player instance
		sessionManager.release() // and the media session
		audioFocusHandler.abandon() // ...and the audio focus

		unregisterReceiverSafe(noisyReceiver)
		EventBus.unsubscribe(this)
		Radio.removeListener(radioWatcher)
	}

	override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
		startForegroundSafe()
		return super.onStartCommand(intent, flags, startId)
	}

	// will be called from the fragment onStart to ensure that it's always started
	private fun startForegroundSafe() {
		if (foregrounded) return

		// try/catch because the store reports a ForegroundServiceStartNotAllowedException!
		try {
			foregrounded = true
			if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) startForeground(MediaNotificationManager.NOTIFICATION_ID, notificationManager.createNotification(), FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
			else startForeground(MediaNotificationManager.NOTIFICATION_ID, notificationManager.createNotification())

		} catch (_: Exception) {
			foregrounded = false
		}
	}

	// restores state (from the State object) from a previous session
	private fun restoreState(isBootstrapping: Boolean = false) {
		if (!loadSavedTrack()) return
		if (isBootstrapping) {
			EventBus.send(
				SystemEvent(
					EventSource.SERVICE,
					EventType.SEEK_UPDATE_USER
				)
			) // notify the session
		}
		if (State.isPlaying) {
			playPause(State.isPlaying)
			EventBus.send(
				SystemEvent(EventSource.SERVICE, EventType.PLAY)
			)
		}
	}

	/** Loads the saved track where it stopped. False when its file is gone or can't be played. */
	private fun loadSavedTrack(): Boolean {
		if (!State.Track.exists) return false
		if (!setTrack(State.Track.path, false)) return false
		// The app may have started before the drive with the track was mounted, and knows only its path.
		if (!State.Track.isSet) sendMetadataUpdate(State.Track.path)
		updateSeek(State.Track.seek)
		return true
	}

	// playback
	/** False when the file can't be played. */
	private fun setTrack(path: String, updatePlaylist: Boolean = true): Boolean {
		if (updatePlaylist || State.queue.isEmpty()) {
			State.queue.playFolderFrom(path)
			EventBus.send(SystemEvent(EVENT_SOURCE, EventType.QUEUE_CHANGED))
		}
		State.queue.setTrack(path)

		sourceLoaded = player.prepareSource(path)
		if (!sourceLoaded) return false
		// A freshly prepared player runs at 1×; keep the speed chosen in the settings.
		updatePlaybackSpeed(State.playbackSpeed)
		return true
	}
	private fun playTrack(path: String?, updatePlaylist: Boolean = true) {
		if (path == null) return

		// Ask for focus before touching the player, so a refusal leaves the current track as it was.
		if (!takeFocus()) return

		val prepared = setTrack(path, updatePlaylist)
		State.Track.seek = 0 // a new track starts from the top, even one that won't play
		sendMetadataUpdate(path)
		if (!prepared) {
			stopAfterError()
			return
		}

		setPlaying(true)
	}
	private fun playPause(play: Boolean) {
		if (play) {
			// An error empties the player, and at the start the drive may not be there yet.
			if (!sourceLoaded && !loadSavedTrack()) {
				stopAfterError()
				return
			}
			if (!takeFocus()) return

		} else {
			audioFocusHandler.abandon()
		}
		setPlaying(play)
	}

	// Starts or pauses the player and leaves the audio focus as it is.
	private fun setPlaying(play: Boolean) {
		if (play) {
			registerReceiver(noisyReceiver, noisyIntentFilter) // headphone removal
			State.mediaKeys.claim()
		} else {
			unregisterReceiverSafe(noisyReceiver)
		}

		State.isPlaying = play
		player.playPause(play)
		sendAudioEffectControl(play)
		sendSeekUpdates(play)
	}

	// The screens show the music as playing as soon as "play" is pressed. When a phone call does not
	// let it start, they are told it is still paused.
	private fun takeFocus(): Boolean {
		val granted = audioFocusHandler.request()
		if (!granted && !player.isPlayingSafe) sendPauseLater()
		return granted
	}

	private fun updatePlaybackSpeed(speed: Float = 1F) {
		// the store reports an IllegalStateException crashes over here, so try/catch that sumbitch!
		try {
			val wasPaused = !player.isPlaying
			player.playbackParams = player.playbackParams.setSpeed(speed)

			// apparently, setting the playback speed while paused, resumes playback, so force it here.
			// no need to send any further notifications/events, so directly call the player's pause function
			if (wasPaused) player.playPause(false)
		}
		catch (e: Exception) {
			Log.d(PlaybackManager::class.simpleName, "updatePlaybackSpeed: ${e.message}")
		}
	}

	// With chapters, "next" and "previous" move between chapters first and leave the track only at its ends.
	private fun playNext() {
		val nextChapter = if (State.Track.hasChapters) State.Track.chapters.nextAfter(position.toLong()) else null
		if (nextChapter == null) {
			playTrack(State.queue.getNextTrack(false), false)
			return
		}
		updateSeek(nextChapter.startTime.toPlayerPosition())
		if (!player.isPlayingSafe) playPause(true)
	}
	private fun playPrev() {
		val prevChapter = if (State.Track.hasChapters) State.Track.chapters.previousFor(position.toLong()) else null
		if (prevChapter == null) {
			playTrack(State.queue.getPreviousTrack(), false)
			return
		}
		updateSeek(prevChapter.startTime.toPlayerPosition())
		if (!player.isPlayingSafe) playPause(true)
	}

	// seek
	// Without a file there is nothing to move; the update puts the seek bar back where it was.
	private fun updateSeek(mils: Int) {
		if (sourceLoaded) player.seekTo(mils)
		sendSingleSeekUpdate()
	}
	private fun sendSeekUpdates(toggleDispatch: Boolean = true) {
		Moirai.MAIN.removeCallbacks(seekTicker)
		if (toggleDispatch) Moirai.MAIN.post(seekTicker)
	}

	private fun fastForward() {
		updateSeek(position + State.seekJump * 1000)
	}
	private fun rewind() {
		updateSeek(position - State.seekJump * 1000)
	}

	// used to update the seek (used for when the playback is stopped but the user changes seek)
	private fun sendSingleSeekUpdate() {
		State.Track.seek = position
		EventBus.send(SystemEvent(EVENT_SOURCE, EventType.SEEK_UPDATE))
	}

	// metadata
	private fun sendMetadataUpdate(path: String) {
		State.Track.update(path)
		EventBus.send(SystemEvent(EVENT_SOURCE, EventType.METADATA_UPDATE))
	}

	private fun sendAudioEffectControl(play: Boolean = false) {
		val action = if (play) AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION else AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION

		val intent = Intent(action)
		intent.putExtra(AudioEffect.EXTRA_AUDIO_SESSION, player.audioSessionId)
		intent.putExtra(AudioEffect.EXTRA_PACKAGE_NAME, packageName)
		sendBroadcast(intent)
	}

	// A phone call borrows the sound: the music pauses and goes on after it. Another app that takes
	// the sound for good takes the keys too.
	override fun onAudioFocusChange(focusChange: Int) {
		if (focusChange == AudioManager.AUDIOFOCUS_LOSS) State.mediaKeys.handOver()
		when (audioFocusHandler.responseTo(focusChange, player.isPlayingSafe)) {
			FocusResponse.PAUSE -> {
				setPlaying(false)
				EventBus.send(SystemEvent(EVENT_SOURCE, EventType.PAUSE))
			}
			FocusResponse.RESUME -> {
				playPause(true)
				if (player.isPlayingSafe) EventBus.send(SystemEvent(EVENT_SOURCE, EventType.PLAY))
			}
			FocusResponse.NONE -> {}
		}
	}

	// The headphones were pulled, or the sleep timer ran out, maybe during a phone call. Pause the way
	// the pause button does, so nothing resumes playback behind the user's back.
	private fun pauseUnasked() {
		if (!player.isPlayingSafe && !audioFocusHandler.interrupted) return
		playPause(false)
		EventBus.send(SystemEvent(EVENT_SOURCE, EventType.PAUSE))
	}

	// The player can go on sounding after it reports an error, so it is emptied: what the screens
	// show as paused is silent. The next play loads the track again.
	private fun stopAfterError() {
		sourceLoaded = false
		player.reset()
		State.isPlaying = false
		sendSeekUpdates(false)
		audioFocusHandler.abandon()
		unregisterReceiverSafe(noisyReceiver)
		sendPauseLater()
	}

	// Posted, so everyone hears it after the "play" that failed, which may still be on its way.
	private fun sendPauseLater() {
		Moirai.MAIN.post { EventBus.send(SystemEvent(EVENT_SOURCE, EventType.PAUSE)) }
	}

	// on playback completion
	override fun onCompletion(mp: MediaPlayer) {
		// sometimes onComplete is called when it's not actually on complete!!
		// I imagine that this happens due to some race condition where the next track is already loaded, then this hits!!
		if (position <= ON_COMPLETION_THRESHOLD) return

		var nextTrack = State.queue.getNextTrack(true)

		// at the end of the playlist, getNextTrack returns null if not on repeat, so the nextTrack is set manually to the starting track...
		val playlistEnd = nextTrack == null
		if (playlistEnd) nextTrack = State.queue.getTrackByIndex(0)

		if (nextTrack == null) return

		playTrack(nextTrack, false)
		EventBus.send(SystemEvent(EVENT_SOURCE, EventType.PLAY_ITEM, nextTrack))

		// ...and then paused immediately
		if (playlistEnd) {
			playPause(false)
			EventBus.send(SystemEvent(EVENT_SOURCE, EventType.PAUSE))
		}
	}

	// event bus handler
	override fun receive(data: EventBus.EventData) {
		if (data !is SystemEvent || data.source == EVENT_SOURCE) return

		when (data.type) {
			EventType.APP_FOREGROUNDED -> startForegroundSafe()
			EventType.PLAY_ITEM -> playTrack(data.extras)
			EventType.PLAY_FROM_QUEUE -> playTrack(data.extras, false)
			EventType.PLAY -> playPause(true)
			EventType.PAUSE -> playPause(false)
			EventType.SEEK_UPDATE -> data.extras.toLongOrNull()?.let { updateSeek(it.toPlayerPosition()) }
			EventType.FF -> fastForward()
			EventType.RW -> rewind()
			EventType.PLAYBACK_SPEED -> updatePlaybackSpeed(State.playbackSpeed)

			// queue
			EventType.CYCLE_REPEAT -> State.queue.cycleRepeatMode()
			EventType.CYCLE_SHUFFLE -> State.queue.toggleShuffle()
			EventType.PLAY_PREVIOUS -> playPrev()
			EventType.PLAY_NEXT -> playNext()
			EventType.PLAY_SELECTED -> playTrack(State.queue.getTrackByIndex(0), false)

			EventType.SLEEP_TIMER_FINISH -> pauseUnasked()

			// The screen asks for the saved track when it opens. Restoring reloads the player, so
			// leave it alone while it plays (the screen is recreated at every day/night switch).
			EventType.METADATA_UPDATE -> if (!player.isPlayingSafe) restoreState()
		}
	}

	override fun onBind(intent: Intent?): IBinder? { return null }

	companion object {
		private const val EVENT_SOURCE = EventSource.SERVICE
		private const val SEEK_UPDATE_PERIOD = 1000L
		private const val ON_COMPLETION_THRESHOLD = 1000L

		// MediaPlayer positions are Int milliseconds.
		private fun Long.toPlayerPosition(): Int = coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()

		private var instance: PlaybackManager? = null

		val isPlaying: Boolean
			get() = instance?.player.isPlayingSafe

		/** Moves playback to [positionMillis]; the media session hears it too, for the notification's seek bar. */
		fun requestSeek(source: Int, positionMillis: Long) {
			EventBus.send(SystemEvent(source, EventType.SEEK_UPDATE, positionMillis.toString()))
			EventBus.send(SystemEvent(source, EventType.SEEK_UPDATE_USER, positionMillis.toString()))
		}

		private fun registerSelf(i: PlaybackManager) {
			instance = i
		}
	}
}
