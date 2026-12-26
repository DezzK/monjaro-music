package com.github.dezzk.monjaro_music.api

import android.content.Context
import android.content.pm.PackageManager

/** The app itself, as another app finds it. */
object MonjaroMusic {
	const val PACKAGE = BuildConfig.MUSIC_PACKAGE

	/** Null when it is not installed. */
	fun installedVersion(context: Context): String? = try {
		context.packageManager.getPackageInfo(PACKAGE, 0).versionName
	} catch (_: PackageManager.NameNotFoundException) {
		null
	}
}
