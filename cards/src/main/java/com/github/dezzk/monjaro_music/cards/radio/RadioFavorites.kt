package com.github.dezzk.monjaro_music.cards.radio

import android.content.Context
import android.widget.Toast
import com.github.dezzk.monjaro_music.api.RadioState
import com.github.dezzk.monjaro_music.api.RadioStation
import com.github.dezzk.monjaro_music.api.RadioTuner
import com.github.dezzk.monjaro_music.cards.R

/** Stars or unstars [station] from the radio card or the list; with the favorites full it says so instead. */
fun RadioTuner.toggleFavoriteOrExplain(station: RadioStation, context: Context) {
	if (state.canToggleFavorite(station)) toggleFavorite(station)
	else Toast.makeText(context, context.getString(R.string.radioFavoritesFull, RadioState.FAVORITES_MAX), Toast.LENGTH_LONG).show()
}
