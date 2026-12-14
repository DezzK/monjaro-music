package com.github.dezzk.monjaro_music.app.library

import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import com.github.dezzk.monjaro_music.R
import com.github.dezzk.monjaro_music.app.settings.SleepTimer
import com.github.dezzk.monjaro_music.core.Moirai
import com.github.dezzk.monjaro_music.core.evt.EventBus
import com.github.dezzk.monjaro_music.core.ext.formatDuration
import com.github.dezzk.monjaro_music.data.EventSource
import com.github.dezzk.monjaro_music.data.EventType
import com.github.dezzk.monjaro_music.data.Settings
import com.github.dezzk.monjaro_music.data.State
import com.github.dezzk.monjaro_music.data.SystemEvent
import com.github.dezzk.monjaro_music.databinding.SettingsPanelBinding

/** Playback speed, the long-press skip, the sleep timer. The theme follows the car and is only described. */
class SettingsPanel(private val binding: SettingsPanelBinding) : EventBus.Subscriber {

	private val context = binding.root.context
	private val sleepButtons = ArrayList<Pair<Int, TextView>>()

	fun initialize() {
		EventBus.subscribe(this)

		binding.speedDown.setOnClickListener { changeSpeed(-Settings.SPEED_STEP) }
		binding.speedUp.setOnClickListener { changeSpeed(Settings.SPEED_STEP) }
		binding.seekJumpDown.setOnClickListener { changeSeekJump(-1) }
		binding.seekJumpUp.setOnClickListener { changeSeekJump(1) }

		val inflater = LayoutInflater.from(context)
		for (minutes in listOf(SLEEP_OFF) + Settings.SLEEP_TIMER_MINUTES) {
			val button = inflater.inflate(R.layout.sleep_option, binding.sleepOptions, false) as TextView
			button.text = if (minutes == SLEEP_OFF) context.getString(R.string.sleepOff) else context.getString(R.string.minutesValue, minutes)
			button.setOnClickListener {
				if (minutes == SLEEP_OFF) SleepTimer.cancel() else SleepTimer.start(minutes)
				render()
			}
			binding.sleepOptions.addView(button)
			sleepButtons += minutes to button
		}

		render()
	}

	fun release() {
		EventBus.unsubscribe(this)
	}

	/** Puts the sleep timer's choices under its label, for a card too narrow to hold both in a row. */
	fun useCompactLayout() {
		val gap = context.resources.getDimensionPixelSize(R.dimen.spaceMedium)
		binding.sleepRow.orientation = LinearLayout.VERTICAL
		binding.sleepRow.gravity = Gravity.START
		binding.sleepRow.setPadding(0, gap, 0, gap)
		binding.sleepLabel.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
		(binding.sleepOptions.layoutParams as ViewGroup.MarginLayoutParams).topMargin = gap
	}

	private fun changeSpeed(delta: Float) {
		State.playbackSpeed = (State.playbackSpeed + delta).coerceIn(Settings.SPEED_MIN, Settings.SPEED_MAX)
		EventBus.send(SystemEvent(EventSource.LIBRARY, EventType.PLAYBACK_SPEED))
		render()
	}

	// The skip steps through a list of comfortable values rather than by a fixed amount.
	private fun changeSeekJump(direction: Int) {
		val steps = Settings.SEEK_JUMP_SECONDS
		val current = steps.indexOfFirst { it >= State.seekJump }.takeIf { it >= 0 } ?: steps.lastIndex
		State.seekJump = steps[(current + direction).coerceIn(0, steps.lastIndex)]
		render()
	}

	private fun render() {
		binding.speedValue.text = context.getString(R.string.speedValue, State.playbackSpeed)
		binding.speedDown.isEnabled = State.playbackSpeed > Settings.SPEED_MIN
		binding.speedUp.isEnabled = State.playbackSpeed < Settings.SPEED_MAX
		binding.seekJumpValue.text = context.getString(R.string.secondsValue, State.seekJump)

		for ((minutes, button) in sleepButtons) button.isActivated = minutes == SleepTimer.activeMinutes
		renderSleepLeft()
	}

	private fun renderSleepLeft() {
		val active = SleepTimer.activeMinutes != SLEEP_OFF
		binding.sleepRemaining.visibility = if (active) View.VISIBLE else View.GONE
		binding.sleepRemaining.text = context.getString(R.string.sleepRemaining, formatDuration(SleepTimer.millisLeft))
	}

	override fun receive(data: EventBus.EventData) {
		if (data !is SystemEvent) return
		when (data.type) {
			EventType.SLEEP_TIMER_TICK -> Moirai.MAIN.post { renderSleepLeft() }
			EventType.SLEEP_TIMER_FINISH -> Moirai.MAIN.post { render() }
		}
	}

	companion object {
		private const val SLEEP_OFF = 0
	}
}
