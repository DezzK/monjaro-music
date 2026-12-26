package com.github.dezzk.monjaro_music.app

import android.app.Application
import android.content.Context
import com.github.dezzk.monjaro_music.app.player.MusicPlayer
import com.github.dezzk.monjaro_music.app.player.SavedState
import com.github.dezzk.monjaro_music.app.radio.Radio
import com.github.dezzk.monjaro_music.files.MusicFiles

/** Holds the player and the radio, one of each per process, whichever part of the app started it. */
class MusicApp : Application() {

	lateinit var saved: SavedState
		private set
	lateinit var radio: Radio
		private set
	lateinit var player: MusicPlayer
		private set

	override fun onCreate() {
		super.onCreate()
		MusicFiles.initialize(this)
		saved = SavedState(getSharedPreferences(PREFERENCES, MODE_PRIVATE))
		radio = Radio(this)
		player = MusicPlayer(this, saved, radio)
	}

	companion object {
		private const val PREFERENCES = "Minimalist"

		fun of(context: Context): MusicApp = context.applicationContext as MusicApp
	}
}
