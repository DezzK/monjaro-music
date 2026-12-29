package com.github.dezzk.monjaro_music.cards

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import androidx.annotation.LayoutRes

/** Fills [container] with a segment for each of [options], of which one is chosen. */
class SegmentGroup<T>(
	container: ViewGroup,
	options: List<T>,
	label: (T) -> CharSequence,
	@LayoutRes segment: Int = R.layout.segment,
	onPick: (T) -> Unit,
) {
	private val segments = options.map { option ->
		val view = LayoutInflater.from(container.context).inflate(segment, container, false) as TextView
		view.text = label(option)
		view.setOnClickListener { onPick(option) }
		container.addView(view)
		option to view
	}

	/** Marks the chosen option; a pick alone does not. */
	fun choose(chosen: T) {
		for ((option, view) in segments) view.isActivated = option == chosen
	}

	fun setEnabled(enabled: Boolean) {
		for ((_, view) in segments) view.isEnabled = enabled
	}
}
