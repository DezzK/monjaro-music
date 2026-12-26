package com.github.dezzk.monjaro_music.app.player

import android.media.MediaPlayer

/**
 * Created by muhammad.mohsen on 2/17/2019.
 * Contains functions that encapsulate MediaPlayer's crappy API
 */

fun MediaPlayer.playPause(play: Boolean) {
	try {
		if (play) start()
		else pause()

	} catch (e: Exception) {
		e.printStackTrace()
	}
}

/** False when the file can't be opened: gone with its drive, or not audio after all. */
fun MediaPlayer.prepareSource(path: String): Boolean {
	return try {
		reset()
		setDataSource(path)
		prepare()
		true

	} catch (e: Exception) {
		e.printStackTrace()
		false
	}
}

val MediaPlayer?.isPlayingSafe: Boolean
	get() {
		if (this == null) return false

		return try {
			isPlaying

		} catch (e: Exception) {
			false
		}
	}

val MediaPlayer.currentPositionSafe: Int
	get() {
		return try {
			currentPosition
		} catch (e: Exception) {
			0
		}
	}
