package com.github.dezzk.monjaro_music.cards.radio

import android.content.Context
import com.github.dezzk.monjaro_music.api.RadioBand
import com.github.dezzk.monjaro_music.api.RadioState
import com.github.dezzk.monjaro_music.api.RadioStation
import com.github.dezzk.monjaro_music.cards.R
import com.github.dezzk.monjaro_music.cards.TrackLabels

/**
 * What the radio card's top and the mini player say about the radio now: the station, or what
 * the tuner is busy with, or why there is no radio.
 */
data class RadioHeadline(
	val title: String,
	val text: String,
	/** A small label under the text: the station's genre, or a warning. */
	val tag: String = "",
	val tagIsWarning: Boolean = false,
	/** The title is a status, not a station's name. */
	val titleMuted: Boolean = false,
	/** No station comes in at the frequency. */
	val frequencyMuted: Boolean = false,
	/** The tuner is moving: seeking or scanning. */
	val busy: Boolean = false,
	/** The tuned frequency, "101.8", or a blank with nothing tuned. */
	val frequency: String = "",
) {
	companion object {
		fun of(state: RadioState, context: Context): RadioHeadline {
			val station = state.tuned
			val band = station?.band
			val headline = when {
				state.connection == RadioState.Connection.UNAVAILABLE ->
					RadioHeadline(context.getString(R.string.radioUnavailable), context.getString(R.string.radioUnavailableText), titleMuted = true)
				state.connection != RadioState.Connection.CONNECTED ->
					RadioHeadline(context.getString(R.string.radioConnecting), "", titleMuted = true)
				station == null || band == null ->
					RadioHeadline(context.getString(R.string.radioOff), context.getString(R.string.radioOffText), titleMuted = true)
				state.scanning -> RadioHeadline(
					context.getString(R.string.radioScanning),
					context.getString(R.string.radioScanningText, band.name, state.stations.size),
					busy = true,
				)
				state.seeking -> RadioHeadline(
					context.getString(R.string.radioSeeking),
					context.getString(when (state.seekUp) {
						true -> R.string.radioSeekingUp
						false -> R.string.radioSeekingDown
						null -> R.string.radioSeekingAny
					}),
					titleMuted = true,
					busy = true,
				)
				!station.onSignal -> RadioHeadline(
					frequencyName(station, band, context),
					context.getString(R.string.radioNoSignalText),
					tag = context.getString(R.string.radioNoSignal),
					tagIsWarning = true,
					frequencyMuted = true,
				)
				band == RadioBand.AM -> RadioHeadline(frequencyName(station, band, context), context.getString(R.string.radioAmNoRds))
				else -> RadioHeadline(stationName(station, context), nowOnAir(station), tag = genre(station))
			}
			val frequency = if (station != null && band != null) band.format(station.frequency) else context.getString(R.string.radioBlankFrequency)
			return headline.copy(frequency = frequency)
		}

		/** The RDS name, or the frequency and band for a station that sends none. */
		fun stationName(station: RadioStation, context: Context): String {
			val band = station.band ?: return station.name
			return station.name.ifEmpty { frequencyName(station, band, context) }
		}

		/** "93.5 FM". */
		private fun frequencyName(station: RadioStation, band: RadioBand, context: Context): String =
			context.getString(R.string.radioFrequency, band.format(station.frequency), band.name)

		/** What the station says is on the air: its radio text, or the artist and title. */
		private fun nowOnAir(station: RadioStation): String {
			val radioText = station.radioText?.trim().orEmpty()
			if (radioText.isNotEmpty()) return radioText
			return TrackLabels.joined(listOf(station.artistText?.trim().orEmpty(), station.titleText?.trim().orEmpty()))
		}

		/** The genre the station sends over RDS; code 0 means none. */
		fun genre(station: RadioStation): String = if (station.ptyCode == NO_GENRE) "" else station.ptyName?.trim().orEmpty()

		private const val NO_GENRE = 0
	}
}
