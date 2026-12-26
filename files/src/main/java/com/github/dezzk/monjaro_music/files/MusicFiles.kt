package com.github.dezzk.monjaro_music.files

import android.content.Context

/** What this module needs from the app it runs in. Call [initialize] when the app's process starts. */
object MusicFiles {
	internal lateinit var context: Context
		private set

	fun initialize(context: Context) {
		this.context = context.applicationContext
		FileMetadata.initialize(this.context)
	}
}
