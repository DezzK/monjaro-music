package com.github.dezzk.monjaro_music.app.player

import android.os.CountDownTimer
import com.github.dezzk.monjaro_music.api.SleepTimerState

/** Counts down to [onFinish]. Lives as long as the process; not saved. */
class SleepTimer(private val onTick: () -> Unit, private val onFinish: () -> Unit) {

	private var timer: CountDownTimer? = null

	/** Null while it is off. */
	var state: SleepTimerState? = null
		private set

	fun start(minutes: Int) {
		cancel()
		val millis = minutes * MILLIS_PER_MINUTE
		state = SleepTimerState(minutes, millis)
		timer = object : CountDownTimer(millis, TICK_MILLIS) {
			override fun onTick(millisUntilFinished: Long) {
				state = SleepTimerState(minutes, millisUntilFinished)
				this@SleepTimer.onTick()
			}

			override fun onFinish() {
				state = null
				this@SleepTimer.onFinish()
			}
		}.start()
	}

	fun cancel() {
		timer?.cancel()
		timer = null
		state = null
	}

	private companion object {
		const val TICK_MILLIS = 1000L
		const val MILLIS_PER_MINUTE = 60_000L
	}
}
