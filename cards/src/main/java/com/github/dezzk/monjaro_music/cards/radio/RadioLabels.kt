package com.github.dezzk.monjaro_music.cards.radio

import androidx.annotation.StringRes
import com.github.dezzk.monjaro_music.api.RadioBand
import com.github.dezzk.monjaro_music.cards.R

/** What the band's frequencies are counted in: "МГц" or "кГц". */
@get:StringRes
val RadioBand.unit: Int
	get() = when (this) {
		RadioBand.FM -> R.string.radioUnitMhz
		RadioBand.AM -> R.string.radioUnitKhz
	}
