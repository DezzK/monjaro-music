package com.github.dezzk.monjaro_music.api

import androidx.annotation.MainThread

/**
 * The player as a screen sees it: what it is doing now and what it can be told to do. The app's own
 * window has the player itself, another app a [PlayerClient] connected to it.
 *
 * A command returns at once and says nothing about how it went: that shows in the next [state].
 */
@MainThread
interface Player {

	fun interface Listener {
		fun onPlayerChanged(state: PlayerState)
	}

	val state: PlayerState

	/** Calls [listener] with the present state right away, then with every new one. */
	fun addListener(listener: Listener)

	fun removeListener(listener: Listener)

	fun play()
	fun pause()

	/** The next chapter, or at the last one the next track. */
	fun next()

	/** The start of this chapter or the one before it, or at the first one the previous track. */
	fun previous()

	/** Jumps [PlayerState.skipSeconds] ahead. */
	fun skipForward()

	/** Jumps [PlayerState.skipSeconds] back. */
	fun skipBack()

	/** Moves to [position], in milliseconds from the start of the track. */
	fun seekTo(position: Long)

	/** Plays the track at [path] and queues its whole folder after it. */
	fun playFolderFrom(path: String)

	/** Plays a track that is already in the queue. */
	fun playFromQueue(path: String)

	/** Makes [paths] the queue and plays it from the start. */
	fun playTracks(paths: List<String>)

	/** Adds [paths] to the end of the queue, leaving out the ones already there. */
	fun enqueue(paths: List<String>)

	fun removeFromQueue(paths: List<String>)

	/** Leaves only the current track in the queue. */
	fun clearQueue()

	fun toggleShuffle()

	/** The next of the [RepeatMode]s. */
	fun cycleRepeat()

	/** Kept within [PlayerSettings.SPEED_MIN] and [PlayerSettings.SPEED_MAX]. */
	fun setSpeed(speed: Float)

	fun setSkipSeconds(seconds: Int)

	/** Pauses the music in [minutes]; a running timer starts over. */
	fun startSleepTimer(minutes: Int)

	fun cancelSleepTimer()

	/** The screens go over to the radio, and it plays; the head unit's audio focus pauses the music. */
	fun openRadio()

	/**
	 * The screens go from the radio back to the music: the steering wheel's keys are the player's
	 * again, and if the radio was playing it stops and the music goes on in its place.
	 */
	fun returnFromRadio()
}

fun Player.togglePlay() = if (state.playing) pause() else play()
