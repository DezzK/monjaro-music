package com.github.dezzk.monjaro_music.app.radio

import android.content.Context
import android.widget.Toast
import com.github.dezzk.monjaro_music.R
import com.github.dezzk.monjaro_music.radio.Radio
import com.github.dezzk.monjaro_music.radio.RadioState
import com.github.dezzk.monjaro_music.radio.RadioStation

/** Stars or unstars [station] from the radio card or the list; with the favorites full it says so instead. */
fun toggleFavorite(context: Context, station: RadioStation) {
	if (Radio.toggleFavorite(station) != Radio.FavoriteResult.FULL) return
	Toast.makeText(context, context.getString(R.string.radioFavoritesFull, RadioState.FAVORITES_MAX), Toast.LENGTH_LONG).show()
}
