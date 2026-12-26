package com.github.dezzk.monjaro_music.cards

import android.graphics.drawable.AnimatedVectorDrawable
import android.widget.ImageView

/**
 * Bounces the bars of the equalizer mark (ic_equalizer) this view shows while [run] holds, and
 * stops them back on the still picture otherwise. Any other picture is left alone.
 */
fun ImageView.runEqualizer(run: Boolean) {
	val equalizer = drawable as? AnimatedVectorDrawable ?: return
	if (run == equalizer.isRunning) return
	if (run) equalizer.start()
	else {
		equalizer.stop()
		equalizer.reset()
	}
}
