package com.github.dezzk.monjaro_music.cards.player

import android.widget.ImageButton
import android.widget.ImageView
import com.github.dezzk.monjaro_music.cards.R
import com.github.dezzk.monjaro_music.files.CoverArt
import com.github.dezzk.monjaro_music.files.Moirai

// What the player card and the mini player draw the same way.

/**
 * Shows the cover of the track at [path], decoded for the view's own width: from the cache at
 * once, otherwise in the background. A track without one gets the placeholder.
 */
fun ImageView.showCoverOf(path: String) {
	val sizePx = layoutParams.width
	tag = path
	val cached = CoverArt.cached(path, sizePx)
	if (cached != null || path.isEmpty()) {
		setCover(cached)
		return
	}

	Moirai.BG.post {
		val cover = CoverArt.load(path, sizePx)
		// The track may have changed while the picture was decoding.
		Moirai.MAIN.post { if (tag == path) setCover(cover) }
	}
}

private fun ImageView.setCover(cover: CoverArt.Cover?) {
	val bitmap = cover?.bitmap
	if (bitmap != null) setImageBitmap(bitmap)
	else setImageResource(R.drawable.cover_placeholder)
}

/** The play button offers pause while the track plays, and play otherwise. */
fun ImageButton.showPlayState(playing: Boolean) {
	setImageResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play)
	contentDescription = context.getString(if (playing) R.string.cdPause else R.string.cdPlay)
}
