package com.github.dezzk.monjaro_music.app.main

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import com.github.dezzk.monjaro_music.R
import com.github.dezzk.monjaro_music.data.State

class MainActivity : AppCompatActivity() {

	override fun onCreate(savedInstanceState: Bundle?) {
		State.initialize(applicationContext)
		// The head unit switches the system night mode with its lights; the app follows it.
		AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
		setTheme(R.style.AppTheme) // replace the splash screen
		// The window's width picks the layout; a split resizes the window and recreates the activity.
		if (WindowLayout.of(resources.configuration).compactPlayer) theme.applyStyle(R.style.ThemeOverlay_Player_Compact, true)

		super.onCreate(savedInstanceState)
		setContentView(R.layout.main_activity)

		if (savedInstanceState == null) {
			supportFragmentManager.beginTransaction()
				.replace(R.id.container, MainFragment.newInstance())
				.commitNow()
		}
	}
}
