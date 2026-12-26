package com.github.dezzk.monjaro_music.cards.radio

import android.content.Context
import android.view.View
import androidx.annotation.ColorRes
import androidx.core.content.ContextCompat
import com.github.dezzk.monjaro_music.api.MultimediaApp
import com.github.dezzk.monjaro_music.api.RadioBand
import com.github.dezzk.monjaro_music.api.RadioState
import com.github.dezzk.monjaro_music.api.RadioTuner
import com.github.dezzk.monjaro_music.api.togglePlay
import com.github.dezzk.monjaro_music.cards.R
import com.github.dezzk.monjaro_music.cards.databinding.RadioCardBinding
import com.github.dezzk.monjaro_music.cards.player.VolumeControl
import com.github.dezzk.monjaro_music.cards.player.showPlayState

/**
 * The radio card, in the player's place: the frequency tile, the station's name and radio text,
 * the tuning scale, the transport, the volume, the favorite star and the band. Without the radio
 * service it offers to try again or to open the head unit's own radio.
 */
class RadioCardController(
	private val binding: RadioCardBinding,
	private val radio: RadioTuner,
	/** In the narrow part of a split the list is not beside the card, and a button opens it. */
	private val onOpenStations: (() -> Unit)?,
) {
	private val context: Context = binding.root.context
	private val volume = VolumeControl(binding.volumeRow)

	fun initialize() {
		binding.playPause.setOnClickListener { radio.togglePlay() }
		binding.seekDown.setOnClickListener { radio.seek(up = false) }
		binding.seekUp.setOnClickListener { radio.seek(up = true) }
		binding.stepDown.setOnClickListener { radio.step(up = false) }
		binding.stepUp.setOnClickListener { radio.step(up = true) }
		binding.favorite.setOnClickListener { radio.state.tuned?.let { radio.toggleFavoriteOrExplain(it, context) } }
		binding.bandFm.text = RadioBand.FM.name
		binding.bandAm.text = RadioBand.AM.name
		binding.bandFm.setOnClickListener { radio.switchBand(RadioBand.FM) }
		binding.bandAm.setOnClickListener { radio.switchBand(RadioBand.AM) }
		binding.retry.setOnClickListener { radio.reconnect() }
		binding.openNativeRadio.setOnClickListener { MultimediaApp.openRadio(context, radio.state.band) }

		onOpenStations?.let { open ->
			binding.openStations.visibility = View.VISIBLE
			binding.openStations.setOnClickListener { open() }
		}
		volume.initialize()
	}

	fun startVolumePolling() = volume.startPolling()

	fun stopVolumePolling() = volume.stopPolling()

	fun render(state: RadioState) {
		val headline = RadioHeadline.of(state, context)
		val available = state.connection != RadioState.Connection.UNAVAILABLE
		val band = state.band
		val tuned = state.tuned

		// Tile
		binding.tileFrequency.visibility = if (available) View.VISIBLE else View.GONE
		binding.tileOff.visibility = if (available) View.GONE else View.VISIBLE
		binding.tileBand.text = band.name
		binding.tileValue.text = headline.frequency
		binding.tileValue.setTextColor(color(if (headline.frequencyMuted) R.color.textSecondary else R.color.textPrimary))
		binding.tileUnit.setText(band.unit)
		binding.tile.foreground = if (headline.busy) ContextCompat.getDrawable(context, R.drawable.cover_ring) else null
		binding.tile.contentDescription = if (tuned != null) context.getString(R.string.radioFrequency, headline.frequency, context.getString(band.unit)) else headline.title

		// Titles
		binding.title.text = headline.title
		binding.title.setTextColor(color(if (headline.titleMuted) R.color.textSecondary else R.color.textPrimary))
		binding.radioText.text = headline.text
		binding.radioText.visibility = if (headline.text.isEmpty()) View.GONE else View.VISIBLE
		binding.tag.text = headline.tag
		binding.tag.visibility = if (headline.tag.isEmpty()) View.GONE else View.VISIBLE
		binding.tag.backgroundTintList = ContextCompat.getColorStateList(context, if (headline.tagIsWarning) R.color.dangerSoft else R.color.chip)
		binding.tag.setTextColor(color(if (headline.tagIsWarning) R.color.dangerText else R.color.textSecondary))

		// Scale and transport, or the ways out when there is no radio
		val shown = if (available) View.VISIBLE else View.GONE
		binding.scale.visibility = shown
		binding.scaleGap.visibility = shown
		binding.transport.visibility = shown
		binding.unavailableActions.visibility = if (available) View.GONE else View.VISIBLE
		binding.scale.show(
			band,
			tuned?.frequency,
			state.favorites.map { it.frequency },
			sweepFrom = when {
				state.scanning -> band.min
				state.seeking -> state.seekFrom
				else -> null
			},
		)
		binding.playPause.showPlayState(state.playing)
		val step = band.format(band.step)
		val unit = context.getString(band.unit)
		binding.stepDown.text = context.getString(R.string.radioStepDown, step)
		binding.stepUp.text = context.getString(R.string.radioStepUp, step)
		binding.stepDown.contentDescription = context.getString(R.string.cdStepDown, step, unit)
		binding.stepUp.contentDescription = context.getString(R.string.cdStepUp, step, unit)
		binding.seekUp.isActivated = state.seeking && state.seekUp == true
		binding.seekDown.isActivated = state.seeking && state.seekUp == false

		// Footer
		binding.favorite.visibility = shown
		binding.bands.visibility = shown
		binding.unavailableNote.visibility = if (available) View.GONE else View.VISIBLE
		val favorite = tuned != null && state.isFavorite(tuned)
		binding.favorite.isEnabled = tuned != null
		binding.favorite.isActivated = favorite
		binding.favorite.setText(if (favorite) R.string.radioInFavorites else R.string.radioAddFavorite)
		binding.favorite.setCompoundDrawablesRelativeWithIntrinsicBounds(if (favorite) R.drawable.ic_star else R.drawable.ic_star_outline, 0, 0, 0)
		binding.bandFm.isActivated = band == RadioBand.FM
		binding.bandAm.isActivated = band == RadioBand.AM
	}

	private fun color(@ColorRes id: Int) = ContextCompat.getColor(context, id)
}
