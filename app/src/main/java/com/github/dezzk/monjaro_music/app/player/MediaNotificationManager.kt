package com.github.dezzk.monjaro_music.app.player

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Context.NOTIFICATION_SERVICE
import android.content.Intent
import android.support.v4.media.session.MediaSessionCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.github.dezzk.monjaro_music.R
import com.github.dezzk.monjaro_music.api.Player
import com.github.dezzk.monjaro_music.api.PlayerState
import com.github.dezzk.monjaro_music.api.togglePlay
import com.github.dezzk.monjaro_music.app.MusicApp
import com.github.dezzk.monjaro_music.app.main.MainActivity
import com.github.dezzk.monjaro_music.files.CoverArt
import com.github.dezzk.monjaro_music.files.Moirai

/**
 * Created by muhammad.mohsen on 5/3/2019.
 * Handles the display/control of the notification
 * P.S. the "NotificationManager" name is already taken!
 */

class MediaNotificationManager(
    private val context: Context,
    private val player: Player,
    sessionToken: MediaSessionCompat.Token
) : Player.Listener {

    private var shown: PlayerState? = null
    private var released = false

    // media notification style
    private val style: androidx.media.app.NotificationCompat.MediaStyle by lazy {
        androidx.media.app.NotificationCompat.MediaStyle()
            .setShowCancelButton(false)
            .setShowActionsInCompactView(Action.PREV, Action.PLAY_PAUSE, Action.NEXT)
            .setMediaSession(sessionToken)
    }

    init {
        createChannel()
        player.addListener(this)
    }

    fun release() {
        released = true
        player.removeListener(this)
    }

    // creates the notification, and displays it
    // the MissingPermission suppression is because this notification should be exempt from this requirement according to:
    // https://developer.android.com/develop/ui/views/notifications/notification-permission#exemptions
    @SuppressLint("MissingPermission", "NotificationPermission")
    fun createNotification(): Notification {

        // click the notification, get the main activity!
        val contentIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            INTENT_FLAGS
        )

        val track = player.state.track
        val notification = NotificationCompat.Builder(context, CHANNEL_ID).apply {
            setContentIntent(contentIntent)
            setContentTitle(track.title)
            setContentText(
                if (track.artist.isEmpty() || track.album.isEmpty()) {
                    track.artist + track.album
                } else {
                    track.artist + " - " + track.album
                }
            )
            setSmallIcon(R.drawable.ic_notification)
            // Only what is already decoded: this also runs on the main thread when the service starts.
            setLargeIcon(CoverArt.cached(track.path, MediaSessionManager.SESSION_COVER_PX)?.bitmap)
            setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            priority = NotificationCompat.PRIORITY_HIGH // for versions prior to Oreo

            setColorized(true)
            color = ContextCompat.getColor(context, R.color.notificationAccent)
            setStyle(style)

            addAction(createAction(R.drawable.ic_notification_prev, Action.PREV))
            addAction(createAction(getPlayPauseIcon(), Action.PLAY_PAUSE))
            addAction(createAction(R.drawable.ic_notification_next, Action.NEXT))

        }.build()

        NotificationManagerCompat.from(context)
            .notify(NOTIFICATION_ID, notification) // display the notification
        return notification
    }

    // creates notification actions
    private fun createAction(iconResId: Int, actionIndex: Int): NotificationCompat.Action {
        val intent = Intent(context, NotificationActionHandler::class.java)
        intent.putExtra(EXTRA, actionIndex)

        val pendingIntent = PendingIntent.getBroadcast(context, actionIndex, intent, INTENT_FLAGS)

        return NotificationCompat.Action(iconResId, actionIndex.toString(), pendingIntent)
    }

    // gets the correct play/pause icon based on current state
    private fun getPlayPauseIcon(): Int {
        return if (player.state.playing) R.drawable.ic_notification_pause else R.drawable.ic_notification_play
    }

    // creates a notification channel to play nice with Oreo and above
    private fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notificationChannelName),
            NotificationManager.IMPORTANCE_LOW
        )
        channel.description = context.getString(R.string.notificationChannelDescription)
        channel.setShowBadge(false)

        val notificationManager =
            context.getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.createNotificationChannel(channel)
    }

    override fun onPlayerChanged(state: PlayerState) {
        val before = shown
        shown = state
        if (before == null || (state.track == before.track && state.playing == before.playing)) return
        Moirai.BG.post {
            CoverArt.load(state.track.path, MediaSessionManager.SESSION_COVER_PX)
            Moirai.MAIN.post { if (!released) createNotification() } // simply recreating the notification updates it
        }
    }

    // basically the notification action click handler (registered statically in the manifest)
    class NotificationActionHandler : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val player = MusicApp.of(context ?: return).player
            when (intent?.getIntExtra(EXTRA, Action.PLAY_PAUSE) ?: Action.PLAY_PAUSE) {
                Action.NEXT -> player.next()
                Action.PLAY_PAUSE -> player.togglePlay()
                else -> player.previous()
            }
        }
    }

    companion object {
        private const val CHANNEL_ID =
            "PLAYBACK_NOTIFICATION" // Android Oreo notification channel name
        const val NOTIFICATION_ID = 124816
        const val EXTRA = "Action"
        const val INTENT_FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_CANCEL_CURRENT

        object Action {
            const val PREV = 0
            const val PLAY_PAUSE = 1
            const val NEXT = 2
        }
    }
}
