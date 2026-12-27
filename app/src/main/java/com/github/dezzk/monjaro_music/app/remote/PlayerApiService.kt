package com.github.dezzk.monjaro_music.app.remote

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.os.RemoteCallbackList
import com.github.dezzk.monjaro_music.api.IPlayerListener
import com.github.dezzk.monjaro_music.api.IPlayerService
import com.github.dezzk.monjaro_music.api.PathList
import com.github.dezzk.monjaro_music.api.PlayQueueState
import com.github.dezzk.monjaro_music.api.Player
import com.github.dezzk.monjaro_music.api.PlayerState
import com.github.dezzk.monjaro_music.api.Track
import com.github.dezzk.monjaro_music.api.toReport
import com.github.dezzk.monjaro_music.app.MusicApp

/**
 * The player for other apps: passes their commands to [MusicPlayer][com.github.dezzk.monjaro_music.app.player.MusicPlayer]
 * and its state to them. They connect through [PlayerClient][com.github.dezzk.monjaro_music.api.PlayerClient].
 * A connection alone starts no music.
 */
class PlayerApiService : Service(), Player.Listener {

	private lateinit var player: Player
	private val clients = RemoteCallbackList<IPlayerListener>()

	// What every client already has; only what differs from it is sent.
	private var sentTrack: Track? = null
	private var sentQueue: PlayQueueState? = null

	override fun onCreate() {
		super.onCreate()
		player = MusicApp.of(this).player
		player.addListener(this)
	}

	override fun onDestroy() {
		player.removeListener(this)
		clients.kill()
		super.onDestroy()
	}

	override fun onBind(intent: Intent): IBinder = binder

	override fun onPlayerChanged(state: PlayerState) {
		val track = state.track.takeIf { it != sentTrack }
		val queue = state.queue.takeIf { it !== sentQueue }
		sentTrack = state.track
		sentQueue = state.queue
		clients.sendToAll { it.send(state, track, queue) }
	}

	/** [track] and [queue] are null when the listener has them already. */
	private fun IPlayerListener.send(state: PlayerState, track: Track?, queue: PlayQueueState?) {
		if (track != null) onTrack(track.toReport())
		if (queue != null) onQueue(queue.toReport())
		onPlayer(state.toReport())
	}

	// Requests arrive on binder threads; the player lives on the main one.
	private val binder = object : IPlayerService.Stub() {
		override fun addListener(listener: IPlayerListener) = onMain {
			clients.register(listener)
			val state = player.state
			listener.trySend { it.send(state, state.track, state.queue) }
		}

		override fun removeListener(listener: IPlayerListener) = onMain { clients.unregister(listener) }

		override fun play() = onMain { player.play() }
		override fun pause() = onMain { player.pause() }
		override fun next() = onMain { player.next() }
		override fun previous() = onMain { player.previous() }
		override fun skipForward() = onMain { player.skipForward() }
		override fun skipBack() = onMain { player.skipBack() }
		override fun seekTo(position: Long) = onMain { player.seekTo(position) }
		override fun playFolderFrom(path: String) = onMain { player.playFolderFrom(path) }
		override fun playFromQueue(path: String) = onMain { player.playFromQueue(path) }
		override fun playTracks(paths: PathList) = onMain { player.playTracks(paths.paths) }
		override fun enqueue(paths: PathList) = onMain { player.enqueue(paths.paths) }
		override fun removeFromQueue(paths: PathList) = onMain { player.removeFromQueue(paths.paths) }
		override fun clearQueue() = onMain { player.clearQueue() }
		override fun toggleShuffle() = onMain { player.toggleShuffle() }
		override fun cycleRepeat() = onMain { player.cycleRepeat() }
		override fun setSpeed(speed: Float) = onMain { player.setSpeed(speed) }
		override fun setSkipSeconds(seconds: Int) = onMain { player.setSkipSeconds(seconds) }
		override fun startSleepTimer(minutes: Int) = onMain { player.startSleepTimer(minutes) }
		override fun cancelSleepTimer() = onMain { player.cancelSleepTimer() }
		override fun returnFromRadio() = onMain { player.returnFromRadio() }
		override fun openRadio() = onMain { player.openRadio() }
	}
}
