package com.github.dezzk.monjaro_music.api

import androidx.annotation.MainThread

/**
 * The car's radio as a screen sees it, the way [Player] is for the music: the app's own window has
 * the radio itself, another app a [RadioClient].
 */
@MainThread
interface RadioTuner {

	fun interface Listener {
		fun onRadioChanged(state: RadioState)
	}

	val state: RadioState

	/** Calls [listener] with the present state right away, then with every new one. */
	fun addListener(listener: Listener)

	fun removeListener(listener: Listener)

	/** Reaches for the head unit's radio unless it is there or on its way; after a failure this tries again. */
	fun connect()

	fun reconnect()

	/** Plays what the tuner is on; with nothing tuned yet, switches to FM, which plays too. */
	fun play()

	fun pause()

	/** Looks for the next station up or down the band; the radio also starts playing. */
	fun seek(up: Boolean)

	/** Moves the tuner one band step, see [RadioBand.step]. */
	fun step(up: Boolean)

	fun switchBand(band: RadioBand)

	fun tune(station: RadioStation)

	/** Asks the tuner for a fresh station list; [RadioState.refreshing] holds until it comes. */
	fun refreshStations()

	fun stopScan()

	/** Does nothing where [RadioState.canToggleFavorite] says no. */
	fun toggleFavorite(station: RadioStation)

	/** Ends a traffic or news announcement and goes back to the station. */
	fun cancelAnnouncement()
}

fun RadioTuner.togglePlay() = if (state.playing) pause() else play()
