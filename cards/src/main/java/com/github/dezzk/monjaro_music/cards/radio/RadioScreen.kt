package com.github.dezzk.monjaro_music.cards.radio

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import com.github.dezzk.monjaro_music.api.RadioState
import com.github.dezzk.monjaro_music.api.RadioTuner
import com.github.dezzk.monjaro_music.cards.R
import com.github.dezzk.monjaro_music.cards.TrackLabels
import com.github.dezzk.monjaro_music.cards.WindowLayout
import com.github.dezzk.monjaro_music.cards.databinding.MusicScreenBinding

/**
 * The radio screen: the radio card and the station list side by side, with an announcement banner
 * over the list. In the narrow part of a split they take turns, like the player and the library:
 * the card leads to the list with its button, and the list's mini player leads back.
 */
class RadioScreen(
	private val binding: MusicScreenBinding,
	private val layout: WindowLayout,
	private val radio: RadioTuner,
	onShowMusic: () -> Unit,
) : RadioTuner.Listener {

	private val card = RadioCardController(binding.radioCard, radio, if (layout.oneCard) ({ showStations(true) }) else null)
	private val stations = StationsController(binding.stations, radio, layout.compactLibrary, onShowMusic)
	private val miniPlayer = if (layout.oneCard) RadioMiniPlayer(binding.stations.miniPlayer, radio) { showStations(false) } else null
	private var stationsShown = false

	fun initialize(saved: Bundle?) {
		card.initialize()
		stations.initialize(saved?.getString(KEY_TAB)?.let { StationsController.Tab.valueOf(it) } ?: StationsController.Tab.FAVORITES)
		miniPlayer?.initialize()
		binding.announcement.hideAnnouncement.setOnClickListener { radio.cancelAnnouncement() }
		placeAnnouncement()

		if (layout.oneCard) {
			binding.radioCard.root.layoutParams.width = ViewGroup.LayoutParams.MATCH_PARENT
			(binding.stations.root.layoutParams as ViewGroup.MarginLayoutParams).marginStart = 0
			showStations(saved?.getBoolean(KEY_STATIONS_SHOWN) == true)
		}
		radio.addListener(this)
	}

	fun release() {
		radio.removeListener(this)
		card.stopVolumePolling()
	}

	fun saveState(outState: Bundle) {
		outState.putString(KEY_TAB, stations.tab.name)
		outState.putBoolean(KEY_STATIONS_SHOWN, stationsShown)
	}

	fun startVolumePolling() = card.startVolumePolling()

	fun stopVolumePolling() = card.stopVolumePolling()

	/** Back: from the list to the card in a narrow split; false when there is nowhere to go. */
	fun onBack(): Boolean {
		if (!layout.oneCard || !stationsShown) return false
		showStations(false)
		return true
	}

	override fun onRadioChanged(state: RadioState) {
		card.render(state)
		stations.render(state)
		miniPlayer?.render(state)
		renderAnnouncement(state)
	}

	private fun showStations(shown: Boolean) {
		stationsShown = shown
		binding.radioCard.root.visibility = if (shown) View.GONE else View.VISIBLE
		binding.stations.root.visibility = if (shown) View.VISIBLE else View.GONE
	}

	// The banner covers the list's top; in a narrow split, whichever card shows.
	private fun placeAnnouncement() {
		if (layout.oneCard) return
		val resources = binding.root.resources
		val params = binding.announcement.root.layoutParams as ViewGroup.MarginLayoutParams
		params.marginStart = binding.radioCard.root.layoutParams.width +
			resources.getDimensionPixelSize(R.dimen.cardGap) +
			resources.getDimensionPixelSize(R.dimen.announcementInset)
	}

	private fun renderAnnouncement(state: RadioState) {
		val kind = state.announcement
		val banner = binding.announcement
		banner.root.visibility = if (kind != null) View.VISIBLE else View.GONE
		if (kind == null) return
		val station = state.station
		banner.announcementTitle.text = TrackLabels.joined(listOf(kind, station?.let { RadioHeadline.stationName(it, binding.root.context) }.orEmpty()))
		banner.announcementText.text = station?.radioText?.trim().orEmpty()
		banner.announcementText.visibility = if (banner.announcementText.text.isEmpty()) View.GONE else View.VISIBLE
	}

	private companion object {
		const val KEY_TAB = "radioTab"
		const val KEY_STATIONS_SHOWN = "radioStationsShown"
	}
}
