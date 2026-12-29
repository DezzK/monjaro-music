package com.github.dezzk.monjaro_music.cards.library

import android.view.View
import android.view.ViewGroup
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes

/** A page the app around the music screen adds to its settings. A button in the settings opens it. */
interface SettingsPage {

	@get:StringRes
	val title: Int

	@get:DrawableRes
	val icon: Int

	/** Asked for once, before the page first shows. */
	fun createView(parent: ViewGroup): View

	/** The page is about to show. */
	fun onShown()
}
