package com.github.dezzk.monjaro_music.app.settings

import android.os.CountDownTimer
import com.github.dezzk.monjaro_music.core.evt.EventBus
import com.github.dezzk.monjaro_music.data.EventSource
import com.github.dezzk.monjaro_music.data.EventType
import com.github.dezzk.monjaro_music.data.SystemEvent

/** Pauses playback after a chosen number of minutes. Lives as long as the process; not saved. */
object SleepTimer {

	private const val TICK_MILLIS = 1000L
	private const val MILLIS_PER_MINUTE = 60_000L

	private var timer: CountDownTimer? = null

	/** The minutes it was started with; 0 when off. */
	var activeMinutes = 0
		private set

	var millisLeft = 0L
		private set

	fun start(minutes: Int) {
		cancel()
		activeMinutes = minutes
		millisLeft = minutes * MILLIS_PER_MINUTE

		timer = object : CountDownTimer(minutes * MILLIS_PER_MINUTE, TICK_MILLIS) {
			override fun onTick(millisUntilFinished: Long) {
				millisLeft = millisUntilFinished
				EventBus.send(SystemEvent(EventSource.SLEEP_TIMER, EventType.SLEEP_TIMER_TICK))
			}

			override fun onFinish() {
				activeMinutes = 0
				millisLeft = 0
				EventBus.send(SystemEvent(EventSource.SLEEP_TIMER, EventType.SLEEP_TIMER_FINISH))
			}
		}.start()
	}

	fun cancel() {
		timer?.cancel()
		timer = null
		activeMinutes = 0
		millisLeft = 0
	}
}
