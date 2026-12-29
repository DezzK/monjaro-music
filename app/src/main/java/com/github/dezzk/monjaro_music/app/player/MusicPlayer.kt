package com.github.dezzk.monjaro_music.app.player

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.media.MediaPlayer
import android.media.audiofx.AudioEffect
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import com.github.dezzk.monjaro_music.api.MultimediaApp
import com.github.dezzk.monjaro_music.api.Player
import com.github.dezzk.monjaro_music.api.PlayerSettings
import com.github.dezzk.monjaro_music.api.PlayerState
import com.github.dezzk.monjaro_music.api.RadioTuner
import com.github.dezzk.monjaro_music.api.Track
import com.github.dezzk.monjaro_music.api.nextAfter
import com.github.dezzk.monjaro_music.api.previousFor
import com.github.dezzk.monjaro_music.app.HeadUnit
import com.github.dezzk.monjaro_music.files.DriveWatcher
import com.github.dezzk.monjaro_music.files.ExplorerFile
import com.github.dezzk.monjaro_music.files.FileMetadata
import com.github.dezzk.monjaro_music.files.Moirai
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList

/**
 * The player: the only object that plays music and the only one that knows what plays. This app's
 * window, the notification, the media session and other apps all show its [state] and send it the
 * same commands.
 *
 * It can sound only while [PlaybackService] runs, between [open] and [close]. A command that needs
 * the sound starts the service and waits for it. Everything here runs on the main thread.
 */
class MusicPlayer(
	private val context: Context,
	private val saved: SavedState,
	private val radio: RadioTuner,
) : Player, MediaPlayer.OnCompletionListener, AudioManager.OnAudioFocusChangeListener {

	/** Whether the music or the radio is on the screens and answers the steering wheel's media keys. */
	val turn = SoundTurn(saved.preferences) { MultimediaApp.releaseMediaKeys(context) }

	val otherSound = OtherSound()

	private val hasRadio = MultimediaApp.hasRadio(context)

	private val queue = PlayQueue(saved.preferences)
	private val audioFocus = AudioFocusHandler(this, context)
	private val sleepTimer = SleepTimer(onTick = ::publish, onFinish = {
		pauseUnasked()
		publish()
	})
	private val listeners = CopyOnWriteArrayList<Player.Listener>()

	private var track = Track()
	private var playing = false

	// Null while the service does not run; the commands that came meanwhile wait for it.
	private var media: MediaPlayer? = null
	private val waiting = ArrayList<() -> Unit>()

	// A player without a prepared file reports an arbitrary number as its position (the native
	// getter fails and leaves the value unset), so positions are only read while a file is loaded.
	private var sourceLoaded = false
	private val position: Int
		get() = media?.takeIf { sourceLoaded }?.currentPositionSafe ?: saved.trackPosition

	// Ticks on the main thread, where all calls to the player are made. Asked for its position from
	// another thread while it loads the next track, the player reports an error, and the app would
	// take the track that starts right after for a failed one.
	private val ticker = object : Runnable {
		override fun run() {
			publish()
			Moirai.MAIN.postDelayed(this, TICK_MILLIS)
		}
	}

	// headphone removal receiver
	private val noisyReceiver = object : BroadcastReceiver() {
		override fun onReceive(context: Context?, intent: Intent?) {
			if (intent?.action != AudioManager.ACTION_AUDIO_BECOMING_NOISY) return
			pauseUnasked()
			publish()
		}
	}
	private val noisyIntentFilter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)

	// The system does not say whose sound it is, but while the music or the radio plays, no other app does.
	private val playbackCallback = object : AudioManager.AudioPlaybackCallback() {
		override fun onPlaybackConfigChanged(configs: List<AudioPlaybackConfiguration>) {
			if (playing || radio.state.playing) return
			val sounds = configs.any { it.audioAttributes.volumeControlStream == AudioManager.STREAM_MUSIC }
			otherSound.onChange(sounds, SystemClock.elapsedRealtime())
		}
	}

	/** Something shows the player, and it does not sound: a press of play/pause means "play". */
	val silent: Boolean
		get() = listeners.isNotEmpty() && !media.isPlayingSafe

	/** The music was on when the app stopped, and nothing else has had the sound since. */
	private val goesOn: Boolean
		get() = saved.playing && turn.holder == SoundTurn.Holder.MUSIC

	init {
		if (HeadUnit.justStarted()) {
			saved.playing = false
			turn.onHeadUnitStarted()
		}
		queue.setTrack(saved.trackPath) // the queue is saved without its position: find the saved track in it
		track = readTrack(saved.trackPath)
		DriveWatcher(context, ::findTrack).start()
	}

	override var state = snapshot()
		private set

	init {
		// The radio has no media session, so the player hears the steering wheel even while the radio
		// plays; its start leaves the keys to the multimedia app that runs it.
		if (hasRadio) radio.addListener {
			if (it.playing) otherSound.forget()
			turn.onRadioPlaying(it.playing)
			publish()
		}
		val audio = context.getSystemService(AudioManager::class.java)
		audio.registerAudioPlaybackCallback(playbackCallback, Moirai.MAIN)
		playbackCallback.onPlaybackConfigChanged(audio.activePlaybackConfigurations) // what sounds already
	}

	override fun addListener(listener: Player.Listener) {
		listeners.add(listener)
		listener.onPlayerChanged(state)
	}

	override fun removeListener(listener: Player.Listener) {
		listeners.remove(listener)
	}

	private fun snapshot() = PlayerState(
		track = track,
		playing = playing,
		position = position.toLong(),
		queue = queue.state,
		speed = saved.speed,
		skipSeconds = saved.skipSeconds,
		sleepTimer = sleepTimer.state,
		radioShown = hasRadio && turn.radioShown,
	)

	/** Ends every change: saves where the track is and tells everyone what is different. */
	private fun publish() {
		val next = snapshot()
		if (next == state) return
		saved.trackPosition = next.position.toInt()
		state = next
		listeners.forEach { it.onPlayerChanged(next) }
	}

	// The service

	/**
	 * The window opened. Goes on with the music if it was on when the app stopped, and otherwise gets
	 * the saved track ready: its drive may have been mounted since.
	 */
	fun restore() {
		val media = media
		if (media == null) playing = goesOn && track.isSet // the service is about to start it
		else if (!media.isPlayingSafe) restoreTrack(goesOn)
		publish()
		PlaybackService.start(context)
	}

	/** The service runs: the player can sound. Restores the saved track, then does what was asked meanwhile. */
	fun open() {
		media = MediaPlayer().apply {
			setAudioAttributes(
				AudioAttributes.Builder()
					.setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
					.setUsage(AudioAttributes.USAGE_MEDIA)
					.build()
			)
			setWakeMode(context, PowerManager.PARTIAL_WAKE_LOCK) // acquire a wake lock so that the system won't shut us down
			setOnCompletionListener(this@MusicPlayer)
			// Returning true keeps the player from also reporting a completion.
			setOnErrorListener { _, _, _ ->
				stopAfterError()
				publish()
				true
			}
		}
		if (hasRadio) radio.connect()

		// A command that woke the service says itself whether to play; the music does not go on by itself then.
		val resume = goesOn && (playing || waiting.isEmpty())
		playing = false
		restoreTrack(resume)

		val commands = waiting.toList()
		waiting.clear()
		commands.forEach { it() }
		publish()
	}

	/** The service stops, and the sound with it. [SavedState.playing] stays, so the next launch goes on. */
	fun close() {
		publish() // saves the position while there is one to read
		Moirai.MAIN.removeCallbacks(ticker)
		context.unregisterReceiverSafe(noisyReceiver)
		audioFocus.abandon()
		media?.release()
		media = null
		sourceLoaded = false
		playing = false
		publish()
	}

	/** Runs [command] now, or as soon as the service has started. */
	private fun withSound(command: () -> Unit) {
		if (media == null) {
			waiting += command
			PlaybackService.start(context)
			return
		}
		command()
		publish()
	}

	private fun change(command: () -> Unit) {
		command()
		publish()
	}

	// Commands

	override fun play() = withSound { playPause(true) }

	override fun pause() {
		if (media != null || waiting.isNotEmpty()) withSound { playPause(false) }
		else change {
			playing = false
			saved.playing = false
		}
	}

	// With chapters, "next" and "previous" move between chapters first and leave the track only at its ends.
	override fun next() = withSound {
		val chapter = if (track.hasChapters) track.chapters.nextAfter(position.toLong()) else null
		if (chapter == null) playTrack(queue.getNextTrack(false)) else playChapter(chapter.startTime)
	}

	override fun previous() = withSound {
		val chapter = if (track.hasChapters) track.chapters.previousFor(position.toLong()) else null
		if (chapter == null) playTrack(queue.getPreviousTrack()) else playChapter(chapter.startTime)
	}

	override fun skipForward() = withSound { moveTo(position + saved.skipSeconds * MILLIS_PER_SECOND) }

	override fun skipBack() = withSound { moveTo(position - saved.skipSeconds * MILLIS_PER_SECOND) }

	override fun seekTo(position: Long) = withSound { moveTo(position) }

	override fun playFolderFrom(path: String) = withSound { playTrack(path, queueFolder = true) }

	override fun playFromQueue(path: String) = withSound { playTrack(path) }

	override fun playTracks(paths: List<String>) = withSound {
		queue.replace(paths)
		playTrack(paths.firstOrNull())
	}

	override fun enqueue(paths: List<String>) = change { queue.append(paths) }

	override fun removeFromQueue(paths: List<String>) = change { queue.remove(paths) }

	override fun clearQueue() = change { queue.clearUpcoming() }

	override fun toggleShuffle() = change { queue.toggleShuffle() }

	override fun cycleRepeat() = change { queue.cycleRepeatMode() }

	override fun setSpeed(speed: Float) = change {
		saved.speed = speed.coerceIn(PlayerSettings.SPEED_MIN, PlayerSettings.SPEED_MAX)
		applySpeed()
	}

	override fun setSkipSeconds(seconds: Int) = change { saved.skipSeconds = seconds }

	override fun startSleepTimer(minutes: Int) = change { sleepTimer.start(minutes) }

	override fun cancelSleepTimer() = change { sleepTimer.cancel() }

	override fun openRadio() = change {
		turn.toRadio()
		radio.connect()
		radio.play()
	}

	override fun returnFromRadio() = change {
		val radioWasPlaying = radio.state.playing
		turn.toMusic()
		radio.pause() // a silent one may still be about to start
		if (radioWasPlaying && track.isSet) play()
	}

	// Loading

	private fun restoreTrack(resume: Boolean) {
		if (loadSavedTrack() && resume) playPause(true)
	}

	/** Loads the saved track where it stopped. False when its file is gone or can't be played. */
	private fun loadSavedTrack(): Boolean {
		val path = saved.trackPath
		val seek = saved.trackPosition
		if (!File(path).exists()) return false
		if (!load(path, queueFolder = false)) return false
		// The app may have started before the drive with the track was mounted, and knows only its path.
		if (!track.isSet) track = readTrack(path)
		moveTo(seek.toLong())
		return true
	}

	/**
	 * The head unit starts apps before it mounts the drives, so a track known only by its path gets its
	 * name when its drive comes. Nothing starts to play by itself.
	 */
	private fun findTrack() {
		if (track.isSet || track.path.isEmpty()) return
		track = readTrack(track.path)
		publish()
	}

	/** False when the file can't be played. */
	private fun load(path: String, queueFolder: Boolean): Boolean {
		val media = media ?: return false
		if (queueFolder || queue.isEmpty()) queue.playFolderFrom(path)
		queue.setTrack(path)

		sourceLoaded = media.prepareSource(path)
		if (!sourceLoaded) return false
		// A freshly prepared player runs at 1×; keep the speed chosen in the settings.
		applySpeed()
		return true
	}

	private fun readTrack(path: String): Track {
		val file = File(path)
		// Nothing of the previous track may linger: its chapters would steer "next".
		if (!ExplorerFile.isTrack(file)) return Track(path)
		return try {
			val tags = FileMetadata.getMetadata(file)
			Track(path, tags.title, tags.artist, tags.album, tags.duration, tags.chapters)
		} catch (e: Exception) {
			Log.e(TAG, "Cannot read $path", e)
			Track(path, file.nameWithoutExtension)
		}
	}

	// Playing

	private fun playTrack(path: String?, queueFolder: Boolean = false) {
		if (path == null) return

		// Ask for focus before touching the player, so a refusal leaves the current track as it was.
		if (!takeFocus()) return

		val prepared = load(path, queueFolder)
		track = readTrack(path)
		saved.trackPath = path
		saved.trackPosition = 0 // a new track starts from the top, even one that won't play
		if (prepared) setPlaying(true) else stopAfterError()
	}

	private fun playChapter(start: Long) {
		moveTo(start)
		if (!media.isPlayingSafe) playPause(true)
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
			audioFocus.abandon()
		}
		setPlaying(play)
	}

	// During a phone call the system may refuse. What sounds goes on then; silence is a pause.
	private fun takeFocus(): Boolean {
		val granted = audioFocus.request()
		if (!granted && !media.isPlayingSafe) playing = false
		return granted
	}

	// Starts or pauses the player and leaves the audio focus as it is.
	private fun setPlaying(play: Boolean) {
		val media = media ?: return
		if (play) {
			context.registerReceiver(noisyReceiver, noisyIntentFilter) // headphone removal
			turn.toMusic()
			otherSound.forget()
		} else {
			context.unregisterReceiverSafe(noisyReceiver)
		}

		playing = play
		saved.playing = play
		media.playPause(play)
		sendAudioEffectControl(media, play)
		tick(play)
	}

	private fun tick(run: Boolean) {
		Moirai.MAIN.removeCallbacks(ticker)
		if (run) Moirai.MAIN.postDelayed(ticker, TICK_MILLIS)
	}

	private fun moveTo(millis: Long) {
		// Without a file there is nothing to move.
		if (sourceLoaded) media?.seekTo(millis.toPlayerPosition())
	}

	private fun applySpeed() {
		val media = media ?: return
		// the store reports an IllegalStateException crashes over here, so try/catch that sumbitch!
		try {
			val wasPaused = !media.isPlaying
			media.playbackParams = media.playbackParams.setSpeed(saved.speed)

			// apparently, setting the playback speed while paused, resumes playback, so force it here.
			if (wasPaused) media.playPause(false)
		} catch (e: Exception) {
			Log.d(TAG, "applySpeed: ${e.message}")
		}
	}

	private fun sendAudioEffectControl(media: MediaPlayer, play: Boolean) {
		val action = if (play) AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION else AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION

		val intent = Intent(action)
		intent.putExtra(AudioEffect.EXTRA_AUDIO_SESSION, media.audioSessionId)
		intent.putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
		context.sendBroadcast(intent)
	}

	// Pausing unasked

	// A phone call borrows the sound: the music pauses and goes on after it. Another app that takes
	// the sound for good takes the keys too.
	override fun onAudioFocusChange(focusChange: Int) {
		if (focusChange == AudioManager.AUDIOFOCUS_LOSS) turn.onSoundTaken()
		when (audioFocus.responseTo(focusChange, media.isPlayingSafe)) {
			FocusResponse.PAUSE -> setPlaying(false)
			FocusResponse.RESUME -> playPause(true)
			FocusResponse.NONE -> {}
		}
		publish()
	}

	// The headphones were pulled, or the sleep timer ran out, maybe during a phone call. Pause the way
	// the pause button does, so nothing resumes playback behind the user's back.
	private fun pauseUnasked() {
		if (!media.isPlayingSafe && !audioFocus.interrupted) return
		playPause(false)
	}

	// The player can go on sounding after it reports an error, so it is emptied: what the screens
	// show as paused is silent. The next play loads the track again.
	private fun stopAfterError() {
		sourceLoaded = false
		media?.reset()
		playing = false
		saved.playing = false
		tick(false)
		audioFocus.abandon()
		context.unregisterReceiverSafe(noisyReceiver)
	}

	// on playback completion
	override fun onCompletion(mp: MediaPlayer) {
		// sometimes onComplete is called when it's not actually on complete!!
		// I imagine that this happens due to some race condition where the next track is already loaded, then this hits!!
		if (position <= ON_COMPLETION_THRESHOLD) return

		// At the end of the queue there is no next track unless it repeats: go back to its first one and stop there.
		val next = queue.getNextTrack(true)
		playTrack(next ?: queue.getTrackByIndex(0))
		if (next == null) playPause(false)
		publish()
	}

	private companion object {
		const val TAG = "MusicPlayer"
		const val TICK_MILLIS = 1000L
		const val MILLIS_PER_SECOND = 1000L
		const val ON_COMPLETION_THRESHOLD = 1000L

		// MediaPlayer positions are Int milliseconds.
		fun Long.toPlayerPosition(): Int = coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
	}
}
