package com.github.dezzk.monjaro_music.app.player

/**
 * Finds the start among the reports of a source that plays. The radio reports a playing station many
 * times over, also for a while after the music has taken the sound from it, and those are no starts.
 */
class PlayingReports {
	private var playing = false

	fun isStart(playing: Boolean): Boolean {
		val started = playing && !this.playing
		this.playing = playing
		return started
	}
}
