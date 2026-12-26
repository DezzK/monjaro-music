package com.github.dezzk.monjaro_music.files

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter

/**
 * Tells when a drive is mounted or gone. A drive behind a USB hub may come without a word from the
 * system (see [ExplorerFile]), so whoever shows the drives should look again now and then too.
 */
class DriveWatcher(private val context: Context, private val onChanged: () -> Unit) {

	private val receiver = object : BroadcastReceiver() {
		override fun onReceive(context: Context, intent: Intent) = onChanged()
	}

	fun start() {
		val filter = IntentFilter().apply {
			addAction(Intent.ACTION_MEDIA_MOUNTED)
			addAction(Intent.ACTION_MEDIA_UNMOUNTED)
			addAction(Intent.ACTION_MEDIA_BAD_REMOVAL)
			addDataScheme("file")
		}
		context.registerReceiver(receiver, filter)
	}

	fun stop() = context.unregisterReceiver(receiver)
}
