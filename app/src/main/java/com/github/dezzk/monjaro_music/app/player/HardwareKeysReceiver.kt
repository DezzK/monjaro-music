package com.github.dezzk.monjaro_music.app.player

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import com.github.dezzk.monjaro_music.app.MusicApp

const val MB_EVENT = "android.intent.action.MEDIA_BUTTON"

/**
 * The head unit sends this broadcast to every app at a press of the steering wheel's play/pause.
 * After a phone call the press may reach nobody else: the player's media session stops getting it,
 * and the head unit's multimedia app may not start the radio. After the car was stopped the player
 * has no session at all until its window opens or it first plays. So when the one whose turn it is
 * stays silent after a press, this starts it, unless another app has answered.
 */
class HardwareKeysReceiver : BroadcastReceiver() {
    private var mainHandler = Handler(Looper.getMainLooper())

    @Suppress("DEPRECATION")
    override fun onReceive(context: Context?, intent: Intent?) {
        Log.d("HardwareKeysReceiver", "Received event: " + intent?.action)
        if (context == null || intent?.action != MB_EVENT) return
        val event = intent.getParcelableExtra<KeyEvent>(Intent.EXTRA_KEY_EVENT) ?: return
        if (event.keyCode != KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) return

        val player = MusicApp.of(context).player
        val radio = MusicApp.of(context).radio
        when (player.turn.holder) {
            SoundTurn.Holder.MUSIC -> startIfSilent(player.otherSound, { player.silent }, player::play)
            SoundTurn.Holder.RADIO -> {
                // A report since the press means that the multimedia app has answered it, maybe by a pause.
                val reports = radio.state.playReports
                startIfSilent(player.otherSound, { radio.state.stopped && radio.state.playReports == reports }, radio::play)
            }
            SoundTurn.Holder.OTHER_APP -> Unit
        }
    }

    /** Gives the one that should answer the press time to start, then starts it if it is still [silent]. */
    private fun startIfSilent(other: OtherSound, silent: () -> Boolean, start: () -> Unit) {
        if (!silent()) return
        val pressedAt = SystemClock.elapsedRealtime()
        mainHandler.postDelayed({ if (silent() && !other.answered(pressedAt)) start() }, other.answerMillis)
    }
}
