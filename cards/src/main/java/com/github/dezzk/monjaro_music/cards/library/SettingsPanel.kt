package com.github.dezzk.monjaro_music.cards.library

import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import com.github.dezzk.monjaro_music.api.Player
import com.github.dezzk.monjaro_music.api.PlayerSettings
import com.github.dezzk.monjaro_music.api.PlayerState
import com.github.dezzk.monjaro_music.cards.R
import com.github.dezzk.monjaro_music.cards.databinding.SettingsPanelBinding
import com.github.dezzk.monjaro_music.cards.formatDuration

/** Playback speed, the long-press skip, the sleep timer. The theme follows the car and is only described. */
class SettingsPanel(private val binding: SettingsPanelBinding, private val player: Player) : Player.Listener {

	private val context = binding.root.context
	private var shown = player.state
	private val sleepButtons = ArrayList<Pair<Int, TextView>>()

	fun initialize() {
		binding.speedDown.setOnClickListener { changeSpeed(-PlayerSettings.SPEED_STEP) }
		binding.speedUp.setOnClickListener { changeSpeed(PlayerSettings.SPEED_STEP) }
		binding.seekJumpDown.setOnClickListener { changeSkip(-1) }
		binding.seekJumpUp.setOnClickListener { changeSkip(1) }

		val inflater = LayoutInflater.from(context)
		for (minutes in listOf(SLEEP_OFF) + PlayerSettings.SLEEP_TIMER_MINUTES) {
			val button = inflater.inflate(R.layout.sleep_option, binding.sleepOptions, false) as TextView
			button.text = if (minutes == SLEEP_OFF) context.getString(R.string.sleepOff) else context.getString(R.string.minutesValue, minutes)
			button.setOnClickListener { if (minutes == SLEEP_OFF) player.cancelSleepTimer() else player.startSleepTimer(minutes) }
			binding.sleepOptions.addView(button)
			sleepButtons += minutes to button
		}

		render()
		player.addListener(this)
	}

	fun release() {
		player.removeListener(this)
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

	private fun changeSpeed(delta: Float) = player.setSpeed(shown.speed + delta)

	// The skip steps through a list of comfortable values rather than by a fixed amount.
	private fun changeSkip(direction: Int) {
		val steps = PlayerSettings.SKIP_SECONDS
		val current = steps.indexOfFirst { it >= shown.skipSeconds }.takeIf { it >= 0 } ?: steps.lastIndex
		player.setSkipSeconds(steps[(current + direction).coerceIn(0, steps.lastIndex)])
	}

	override fun onPlayerChanged(state: PlayerState) {
		val before = shown
		shown = state
		if (state.speed != before.speed || state.skipSeconds != before.skipSeconds || state.sleepTimer != before.sleepTimer) render()
	}

	private fun render() {
		binding.speedValue.text = context.getString(R.string.speedValue, shown.speed)
		binding.speedDown.isEnabled = shown.speed > PlayerSettings.SPEED_MIN
		binding.speedUp.isEnabled = shown.speed < PlayerSettings.SPEED_MAX
		binding.seekJumpValue.text = context.getString(R.string.secondsValue, shown.skipSeconds)

		val timer = shown.sleepTimer
		for ((minutes, button) in sleepButtons) button.isActivated = minutes == (timer?.minutes ?: SLEEP_OFF)
		binding.sleepRemaining.visibility = if (timer != null) View.VISIBLE else View.GONE
		binding.sleepRemaining.text = context.getString(R.string.sleepRemaining, formatDuration(timer?.millisLeft ?: 0L))
	}

	companion object {
		private const val SLEEP_OFF = 0
	}
}
