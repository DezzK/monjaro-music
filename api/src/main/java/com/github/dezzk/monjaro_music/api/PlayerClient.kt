package com.github.dezzk.monjaro_music.api

import android.content.Context
import java.util.concurrent.CopyOnWriteArrayList

/** Monjaro Music's player for another app. While it is not connected, nothing plays: [state] is empty. */
class PlayerClient(context: Context) : ServiceClient<IPlayerService>(context, ACTION, IPlayerService.Stub::asInterface), Player {

	private val listeners = CopyOnWriteArrayList<Player.Listener>()
	// The parts that come on their own, kept until the report that completes the state.
	private var track = Track()
	private var queue = PlayQueueState()

	override var state = PlayerState()
		private set(value) {
			if (field == value) return
			field = value
			listeners.forEach { it.onPlayerChanged(value) }
		}

	private val reports = object : IPlayerListener.Stub() {
		override fun onTrack(track: TrackReport) = onMain { this@PlayerClient.track = track.toTrack() }
		override fun onQueue(queue: QueueReport) = onMain { this@PlayerClient.queue = queue.toQueue() }
		override fun onPlayer(player: PlayerReport) = onMain { state = player.toState(track, queue) }
	}

	override fun IPlayerService.subscribe() = addListener(reports)
	override fun IPlayerService.unsubscribe() = removeListener(reports)

	override fun onLost() {
		track = Track()
		queue = PlayQueueState()
		state = PlayerState()
	}

	override fun addListener(listener: Player.Listener) {
		listeners.add(listener)
		listener.onPlayerChanged(state)
	}

	override fun removeListener(listener: Player.Listener) {
		listeners.remove(listener)
	}

	override fun play() = request { play() }
	override fun pause() = request { pause() }
	override fun next() = request { next() }
	override fun previous() = request { previous() }
	override fun skipForward() = request { skipForward() }
	override fun skipBack() = request { skipBack() }
	override fun seekTo(position: Long) = request { seekTo(position) }
	override fun playFolderFrom(path: String) = request { playFolderFrom(path) }
	override fun playFromQueue(path: String) = request { playFromQueue(path) }
	override fun playTracks(paths: List<String>) = request { playTracks(PathList(paths)) }
	override fun enqueue(paths: List<String>) = request { enqueue(PathList(paths)) }
	override fun removeFromQueue(paths: List<String>) = request { removeFromQueue(PathList(paths)) }
	override fun clearQueue() = request { clearQueue() }
	override fun toggleShuffle() = request { toggleShuffle() }
	override fun cycleRepeat() = request { cycleRepeat() }
	override fun setSpeed(speed: Float) = request { setSpeed(speed) }
	override fun setSkipSeconds(seconds: Int) = request { setSkipSeconds(seconds) }
	override fun startSleepTimer(minutes: Int) = request { startSleepTimer(minutes) }
	override fun cancelSleepTimer() = request { cancelSleepTimer() }
	override fun openRadio() = request { openRadio() }
	override fun returnFromRadio() = request { returnFromRadio() }

	companion object {
		/** The service's action; the app's ApiManifestTest pins it to the manifest. */
		const val ACTION = "com.github.dezzk.monjaro_music.api.PLAYER"
	}
}
