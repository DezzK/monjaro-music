package com.github.dezzk.monjaro_music.app.main

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import com.github.dezzk.monjaro_music.R
import com.github.dezzk.monjaro_music.app.MusicApp
import com.github.dezzk.monjaro_music.app.widget.WidgetCommand
import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Tap
import com.github.dezzk.monjaro_music.cards.WindowLayout

class MainActivity : AppCompatActivity() {

	private val fragment get() = supportFragmentManager.findFragmentById(R.id.container) as MainFragment

	override fun onCreate(savedInstanceState: Bundle?) {
		// The head unit switches the system night mode with its lights; the app follows it.
		AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
		setTheme(R.style.AppTheme) // replace the splash screen
		// The window's width picks the layout; a split resizes the window and recreates the activity.
		theme.applyStyle(WindowLayout.of(resources.configuration).playerSizes, true)

		super.onCreate(savedInstanceState)
		setContentView(R.layout.main_activity)

		if (savedInstanceState == null) {
			supportFragmentManager.beginTransaction()
				.replace(R.id.container, MainFragment.newInstance())
				.commitNow()
			onTapOnWidget(intent)
		}
	}

	override fun onNewIntent(intent: Intent) {
		super.onNewIntent(intent)
		onTapOnWidget(intent)
	}

	private fun onTapOnWidget(intent: Intent) {
		// The list of recent apps repeats the last intent, however long ago the tap was.
		if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
		val (id, command) = WidgetCommand.of(intent) ?: return
		if (command !is WidgetCommand.Open) return
		// The bounds are those of the tapped view.
		if (!command.byButton) intent.sourceBounds?.let { MusicApp.of(this).widgets.onOpenedFrom(id, it.width(), it.height()) }
		if (command.screen == Tap.LIBRARY) fragment.openList()
	}
}
