package com.github.dezzk.monjaro_music.app.player

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.KeyEvent
import com.github.dezzk.monjaro_music.core.evt.EventBus
import com.github.dezzk.monjaro_music.data.EventSource
import com.github.dezzk.monjaro_music.data.EventType
import com.github.dezzk.monjaro_music.data.State
import com.github.dezzk.monjaro_music.data.SystemEvent
import com.github.dezzk.monjaro_music.radio.Radio

const val MB_EVENT = "android.intent.action.MEDIA_BUTTON"

/**
 * After a phone call the steering wheel's play/pause may reach nobody but this broadcast: the
 * player's media session stops getting it, and the head unit's multimedia app may not start the
 * radio. So when whatever holds the keys stays silent after a press, this starts it.
 */
class HardwareKeysReceiver : BroadcastReceiver() {
    private var mainHandler = Handler(Looper.getMainLooper())

    @Suppress("DEPRECATION")
    override fun onReceive(context: Context?, intent: Intent?) {
        Log.d("HardwareKeysReceiver", "Received event: " + intent?.action)
        if (context == null || intent?.action != MB_EVENT) return
        // The keys may belong to the radio now; the broadcast can also start a fresh process.
        State.initialize(context.applicationContext)
        val event = intent.getParcelableExtra<KeyEvent>(Intent.EXTRA_KEY_EVENT) ?: return
        if (event.keyCode != KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) return

        if (State.mediaKeys.ours) {
            startIfSilent({ !PlaybackManager.isPlaying }) { EventBus.send(SystemEvent(EventSource.SESSION, EventType.PLAY)) }
        } else {
            startIfSilent({ Radio.state.stopped }, Radio::play)
        }
    }

    /** Gives the one that should answer the press time to start, then starts it if it is still [silent]. */
    private fun startIfSilent(silent: () -> Boolean, start: () -> Unit) {
        if (!silent()) return
        mainHandler.postDelayed({ if (silent()) start() }, ANSWER_DELAY_MILLIS)
    }

    private companion object {
        // The player's session and the multimedia app start their source well within this.
        const val ANSWER_DELAY_MILLIS = 500L
    }
}
