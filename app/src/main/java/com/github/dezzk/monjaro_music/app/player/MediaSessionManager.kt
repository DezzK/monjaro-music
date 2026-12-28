package com.github.dezzk.monjaro_music.app.player

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import com.github.dezzk.monjaro_music.api.Player
import com.github.dezzk.monjaro_music.api.PlayerState
import com.github.dezzk.monjaro_music.files.CoverArt
import com.github.dezzk.monjaro_music.files.Moirai

/**
 * Created by muhammad.mohsen on 5/11/2019.
 * https://developer.android.com/guide/topics/media-apps/working-with-a-media-session
 * https://developer.android.com/guide/topics/media-apps/mediabuttons
 * Thanks, Google!!
 */
class MediaSessionManager(context: Context, private val player: MusicPlayer) : MediaSessionCompat.Callback(), Player.Listener {

	private val stateBuilder = PlaybackStateCompat.Builder().setActions(SUPPORTED_ACTIONS)
	private val metadataBuilder = MediaMetadataCompat.Builder()
	private val mediaSession = MediaSessionCompat(context, MediaSessionManager::class.java.name)

	private var shown: PlayerState? = null
	private val reported = ReportedPosition()

	val token: MediaSessionCompat.Token = mediaSession.sessionToken

	init {
		mediaSession.isActive = true
		mediaSession.setCallback(this)
		// Comes with the present state: until it has one the session drops play/pause presses, and a
		// track may load later than the press when the drive is not mounted yet.
		player.addListener(this)
	}

	fun release() {
		player.removeListener(this)
		mediaSession.isActive = false
		mediaSession.release()
	}

	// The steering wheel's keys reach the session even while the radio plays; the multimedia app
	// answers them then, so the session lets them go. Only key presses pass here: a media
	// controller's play, pause and skip go straight to the callbacks below and always count.
	override fun onMediaButtonEvent(mediaButtonEvent: Intent): Boolean {
		if (player.turn.holder != SoundTurn.Holder.MUSIC) return true
		return super.onMediaButtonEvent(mediaButtonEvent)
	}

	// media button callbacks
	override fun onPlay() = player.play()
	override fun onPause() = player.pause()
	override fun onStop() = player.pause()
	override fun onSkipToNext() = player.next()
	override fun onSkipToPrevious() = player.previous()
	override fun onSeekTo(pos: Long) = player.seekTo(pos)

	override fun onPlayerChanged(state: PlayerState) {
		val before = shown
		shown = state
		val now = SystemClock.elapsedRealtime()
		if (before != null && state.track == before.track && state.playing == before.playing &&
			state.speed == before.speed && !reported.isOff(state.position, now)) return

		val speed = if (state.playing) state.speed else 0F
		stateBuilder.setState(if (state.playing) PLAYING else PAUSED, state.position, speed, now)
		mediaSession.setPlaybackState(stateBuilder.build())
		reported.report(state.position, speed, now)
		reportTrack(state)
	}

	// Not only for a new track: without fresh metadata the notification's seek bar can stop working
	// (on Android 10, at least). To repro, select a track with album art, close the app, open it
	// again, seek from the app's UI, play, check the notification.
	private fun reportTrack(state: PlayerState) {
		val track = state.track
		Moirai.BG.post {
			metadataBuilder.apply {
				putString(MediaMetadataCompat.METADATA_KEY_TITLE, track.title)
				putString(MediaMetadataCompat.METADATA_KEY_ARTIST, track.artist)
				putString(MediaMetadataCompat.METADATA_KEY_ALBUM, track.album)
				putLong(MediaMetadataCompat.METADATA_KEY_DURATION, track.duration)
				// The launcher's music widget and the notification show this picture.
				putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, CoverArt.load(track.path, SESSION_COVER_PX).bitmap)
			}

			mediaSession.isActive = true
			mediaSession.setMetadata(metadataBuilder.build()) // will this blow up in my face??...it didn't
		}
	}

	companion object {
		const val PLAYING = PlaybackStateCompat.STATE_PLAYING
		const val PAUSED = PlaybackStateCompat.STATE_PAUSED

		/** The cover size handed to the system: the launcher widget and the notification. */
		const val SESSION_COVER_PX = 320

		private const val SUPPORTED_ACTIONS = PlaybackStateCompat.ACTION_PLAY or
				PlaybackStateCompat.ACTION_PLAY_PAUSE or
				PlaybackStateCompat.ACTION_PAUSE or
				PlaybackStateCompat.ACTION_STOP or
				PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
				PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
				PlaybackStateCompat.ACTION_SEEK_TO
	}
}
