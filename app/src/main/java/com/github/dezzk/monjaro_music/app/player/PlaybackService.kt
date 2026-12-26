package com.github.dezzk.monjaro_music.app.player

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.github.dezzk.monjaro_music.app.MusicApp

/**
 * Created by muhammad.mohsen on 11/3/2018.
 * The foreground service that lets [MusicPlayer] sound while no window of the app shows. It also
 * carries what the system shows of the player: the media session and the notification.
 */
class PlaybackService : Service() {

	private lateinit var player: MusicPlayer
	private lateinit var notificationManager: MediaNotificationManager
	private lateinit var sessionManager: MediaSessionManager
	private var foregrounded = false

	override fun onCreate() {
		super.onCreate()
		player = MusicApp.of(this).player
		sessionManager = MediaSessionManager(this, player)
		notificationManager = MediaNotificationManager(this, player, sessionManager.token)
		player.open()
	}

	override fun onDestroy() {
		player.close()
		notificationManager.release()
		sessionManager.release()
	}

	override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
		startForegroundSafe()
		return super.onStartCommand(intent, flags, startId)
	}

	private fun startForegroundSafe() {
		if (foregrounded) return

		// try/catch because the store reports a ForegroundServiceStartNotAllowedException!
		try {
			foregrounded = true
			if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) startForeground(MediaNotificationManager.NOTIFICATION_ID, notificationManager.createNotification(), FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
			else startForeground(MediaNotificationManager.NOTIFICATION_ID, notificationManager.createNotification())

		} catch (_: Exception) {
			foregrounded = false
		}
	}

	override fun onBind(intent: Intent?): IBinder? = null

	companion object {
		/** Also puts a running service back in the foreground, if the system did not let it there before. */
		fun start(context: Context) = ContextCompat.startForegroundService(context, Intent(context, PlaybackService::class.java))
	}
}
