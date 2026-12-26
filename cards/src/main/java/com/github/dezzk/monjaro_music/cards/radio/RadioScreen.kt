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
 * the card leads to the list with its button, and the list's mini player leads back. In an expanding
 * layout the same button opens the list beside the card and closes it.
 */
class RadioScreen(
	private val binding: MusicScreenBinding,
	private val layout: WindowLayout,
	private val radio: RadioTuner,
	onShowMusic: () -> Unit,
	private val onStationsShown: () -> Unit,
) : RadioTuner.Listener {

	private val card = RadioCardController(binding.radioCard, radio, if (layout.listOnDemand) ({ showStations(!stationsShown) }) else null)
	private val stations = StationsController(binding.stations, radio, layout.compactLibrary, onShowMusic)
	private val miniPlayer = if (layout.oneCard) RadioMiniPlayer(binding.stations.miniPlayer, radio) { showStations(false) } else null
	var stationsShown = false
		private set

	fun initialize(saved: Bundle?) {
		card.initialize()
		stations.initialize(saved?.getString(KEY_TAB)?.let { StationsController.Tab.valueOf(it) } ?: StationsController.Tab.FAVORITES)
		miniPlayer?.initialize()
		binding.announcement.hideAnnouncement.setOnClickListener { radio.cancelAnnouncement() }

		if (layout.oneCard) {
			binding.radioCard.root.layoutParams.width = ViewGroup.LayoutParams.MATCH_PARENT
			(binding.stations.root.layoutParams as ViewGroup.MarginLayoutParams).marginStart = 0
		}
		if (layout.listOnDemand) showStations(saved?.getBoolean(KEY_STATIONS_SHOWN) == true) else placeAnnouncement()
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

	/** Back: closes a list opened on demand; false when there is nowhere to go. */
	fun onBack(): Boolean {
		if (!layout.listOnDemand || !stationsShown) return false
		showStations(false)
		return true
	}

	override fun onRadioChanged(state: RadioState) {
		card.render(state)
		stations.render(state)
		miniPlayer?.render(state)
		renderAnnouncement(state)
	}

	fun showStations(shown: Boolean) {
		stationsShown = shown
		binding.radioCard.root.visibility = if (shown && layout.oneCard) View.GONE else View.VISIBLE
		binding.stations.root.visibility = if (shown) View.VISIBLE else View.GONE
		placeAnnouncement()
		onStationsShown()
	}

	// The banner covers the list's top, or the card's while the list is closed; in a narrow split,
	// whichever card shows.
	private fun placeAnnouncement() {
		if (layout.oneCard) return
		val resources = binding.root.resources
		val inset = resources.getDimensionPixelSize(R.dimen.announcementInset)
		val cardWidth = binding.radioCard.root.layoutParams.width
		val banner = binding.announcement.root
		val params = banner.layoutParams as ViewGroup.MarginLayoutParams
		if (binding.stations.root.visibility == View.VISIBLE) {
			params.width = ViewGroup.LayoutParams.MATCH_PARENT
			params.marginStart = cardWidth + resources.getDimensionPixelSize(R.dimen.cardGap) + inset
		} else {
			params.width = cardWidth - 2 * inset
			params.marginStart = inset
		}
		banner.layoutParams = params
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
