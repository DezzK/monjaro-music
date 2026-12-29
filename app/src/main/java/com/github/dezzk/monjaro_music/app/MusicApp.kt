package com.github.dezzk.monjaro_music.app

import android.app.Application
import android.content.Context
import com.github.dezzk.monjaro_music.app.player.MusicPlayer
import com.github.dezzk.monjaro_music.app.player.SavedState
import com.github.dezzk.monjaro_music.app.radio.Radio
import com.github.dezzk.monjaro_music.app.widget.WidgetStore
import com.github.dezzk.monjaro_music.app.widget.Widgets
import com.github.dezzk.monjaro_music.files.MusicFiles

/** Holds the player, the radio and the widgets that show them, one of each per process, whichever part of the app started it. */
class MusicApp : Application() {

	lateinit var saved: SavedState
		private set
	lateinit var radio: Radio
		private set
	lateinit var player: MusicPlayer
		private set
	lateinit var widgets: Widgets
		private set

	override fun onCreate() {
		super.onCreate()
		MusicFiles.initialize(this)
		saved = SavedState(getSharedPreferences(PREFERENCES, MODE_PRIVATE))
		radio = Radio(this)
		player = MusicPlayer(this, saved, radio)
		widgets = Widgets(this, WidgetStore(getSharedPreferences(WIDGET_PREFERENCES, MODE_PRIVATE)), player, radio)
		widgets.refresh()
	}

	companion object {
		private const val PREFERENCES = "Minimalist"
		private const val WIDGET_PREFERENCES = "Widgets"

		fun of(context: Context): MusicApp = context.applicationContext as MusicApp
	}
}
