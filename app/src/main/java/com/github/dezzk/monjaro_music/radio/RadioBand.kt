package com.github.dezzk.monjaro_music.radio

import androidx.annotation.StringRes
import com.github.dezzk.monjaro_music.R

/**
 * The bands the head unit's tuner covers, in the radio service's frequency ids: FM counts tens of
 * kHz (10180 is 101.8 MHz), AM counts kHz. The service tells the bands apart by these ranges alone.
 * DAB has a range of its own in the service, but the cars sold here have no DAB tuner.
 */
enum class RadioBand(
	val min: Int,
	val max: Int,
	/** How far stepUp and stepDown move the tuner. */
	val step: Int,
	@StringRes val unit: Int,
) {
	FM(8750, 10800, 10, R.string.radioUnitMhz),
	AM(531, 1629, 9, R.string.radioUnitKhz);

	operator fun contains(frequency: Int): Boolean = frequency in min..max

	/** "101.8" for FM, "873" for AM; also spells the step, "0.1" and "9". */
	fun format(frequency: Int): String = when (this) {
		FM -> "${frequency / FM_IDS_PER_MHZ}.${frequency % FM_IDS_PER_MHZ / FM_IDS_PER_DECIMAL}"
		AM -> frequency.toString()
	}

	/** Whole units for the tuning scale's labels: "88" for FM, "600" for AM. */
	fun formatWhole(frequency: Int): String = when (this) {
		FM -> (frequency / FM_IDS_PER_MHZ).toString()
		AM -> frequency.toString()
	}

	/** Where [frequency] sits between the band's ends, from 0 to 1. */
	fun fraction(frequency: Int): Float = ((frequency - min).toFloat() / (max - min)).coerceIn(0F, 1F)

	companion object {
		private const val FM_IDS_PER_MHZ = 100
		private const val FM_IDS_PER_DECIMAL = 10

		fun of(frequency: Int): RadioBand? = entries.firstOrNull { frequency in it }
	}
}
