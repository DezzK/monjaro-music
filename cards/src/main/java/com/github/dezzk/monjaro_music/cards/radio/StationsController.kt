package com.github.dezzk.monjaro_music.cards.radio

import android.content.Context
import android.view.View
import androidx.recyclerview.widget.SimpleItemAnimator
import com.github.dezzk.monjaro_music.api.MultimediaApp
import com.github.dezzk.monjaro_music.api.RadioBand
import com.github.dezzk.monjaro_music.api.RadioState
import com.github.dezzk.monjaro_music.api.RadioStation
import com.github.dezzk.monjaro_music.api.RadioTuner
import com.github.dezzk.monjaro_music.cards.R
import com.github.dezzk.monjaro_music.cards.TrackLabels
import com.github.dezzk.monjaro_music.cards.databinding.StationsCardBinding
import com.github.dezzk.monjaro_music.cards.library.showIconOnly
import com.github.dezzk.monjaro_music.cards.showCurrentRow

/**
 * The station list, in the library's place: the favorites or every station found on the band, a
 * way back to the music, a fresh list on request and the head unit's own radio.
 */
class StationsController(
	private val binding: StationsCardBinding,
	private val radio: RadioTuner,
	/** Too narrow for labeled buttons and the long tab name. */
	private val compact: Boolean,
	private val onShowMusic: () -> Unit,
) {
	enum class Tab { FAVORITES, ALL }

	private val context: Context = binding.root.context
	private val adapter = StationAdapter(onClick = { radio.tune(it) }, onStar = { radio.toggleFavoriteOrExplain(it, context) })
	private var state = RadioState()
	private var scrollToCurrent = true

	var tab = Tab.FAVORITES
		private set

	fun initialize(tab: Tab) {
		this.tab = tab
		binding.list.adapter = adapter
		(binding.list.itemAnimator as? SimpleItemAnimator)?.supportsChangeAnimations = false

		binding.music.setOnClickListener { onShowMusic() }
		binding.tabFavorites.setOnClickListener { selectTab(Tab.FAVORITES) }
		binding.tabAll.setOnClickListener { selectTab(Tab.ALL) }
		binding.refresh.setOnClickListener { if (state.scanning) radio.stopScan() else radio.refreshStations() }
		binding.openNativeRadio.setOnClickListener { MultimediaApp.openRadio(context, state.band) }
		if (compact) binding.music.showIconOnly()
	}

	fun render(state: RadioState) {
		this.state = state
		val available = state.connection != RadioState.Connection.UNAVAILABLE
		val searching = state.scanning || state.refreshing

		binding.headerCount.text = when {
			!available -> ""
			searching -> context.getString(R.string.radioSearching)
			else -> TrackLabels.joined(listOf(state.band.name, stationCount(state.stations.size)))
		}

		val counted = { label: Int, count: Int -> TrackLabels.joined(listOf(context.getString(label), if (available) count.toString() else "")) }
		binding.tabFavorites.text = counted(R.string.radioFavorites, state.favorites.size)
		binding.tabAll.text = counted(if (compact) R.string.radioAllStationsShort else R.string.radioAllStations, state.stations.size)
		val showAll = shownTab() == Tab.ALL
		binding.tabFavorites.isActivated = !showAll
		binding.tabAll.isActivated = showAll

		renderRefresh(available)
		renderProgress(state)

		binding.unavailable.visibility = if (available) View.GONE else View.VISIBLE
		binding.list.visibility = if (available) View.VISIBLE else View.GONE
		renderList(available)
	}

	private fun selectTab(tab: Tab) {
		if (this.tab == tab) return
		this.tab = tab
		scrollToCurrent = true
		render(state)
	}

	/** While the tuner scans the list shows what it has found so far, whatever the tab. */
	private fun shownTab(): Tab = if (state.scanning) Tab.ALL else tab

	private fun renderRefresh(available: Boolean) {
		binding.refresh.visibility = if (available) View.VISIBLE else View.GONE
		// The service has no way to stop a refresh, only its own scan.
		binding.refresh.isEnabled = state.canRefresh || state.scanning
		binding.refresh.alpha = if (binding.refresh.isEnabled) 1F else DISABLED_ALPHA
		val label = context.getString(if (state.scanning) R.string.radioStop else R.string.radioRefresh)
		val icon = if (state.scanning) R.drawable.ic_stop else R.drawable.ic_refresh
		binding.refresh.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0)
		binding.refresh.text = label
		if (compact) binding.refresh.showIconOnly()
	}

	private fun renderProgress(state: RadioState) {
		val station = state.tuned
		val band = state.band
		binding.progressRow.visibility = if (state.scanning || state.refreshing) View.VISIBLE else View.GONE
		val sweeping = state.scanning && station != null
		binding.progress.isIndeterminate = !sweeping
		if (sweeping && station != null) {
			binding.progress.max = PROGRESS_STEPS
			binding.progress.progress = (band.fraction(station.frequency) * PROGRESS_STEPS).toInt()
			binding.progressText.text = context.getString(R.string.radioScanProgress, band.format(station.frequency), context.getString(band.unit), state.stations.size)
		} else {
			binding.progressText.setText(R.string.radioRefreshing)
		}
	}

	private fun renderList(available: Boolean) {
		val showAll = shownTab() == Tab.ALL
		val stations = if (showAll) state.stations else state.favorites
		val items: List<StationItem> = stations.map(::item) +
			if (!showAll && stations.isNotEmpty()) listOf(StationItem.Note(context.getString(R.string.radioFavoritesNote, RadioState.FAVORITES_MAX)))
			else emptyList()

		val searching = state.scanning || state.refreshing
		binding.emptyText.visibility = if (available && stations.isEmpty() && !searching) View.VISIBLE else View.GONE
		binding.emptyText.setText(if (showAll) R.string.radioStationsEmpty else R.string.radioFavoritesEmpty)

		val scroll = scrollToCurrent && stations.isNotEmpty()
		if (scroll) scrollToCurrent = false
		adapter.submitList(items) { if (scroll) binding.list.showCurrentRow(items.indexOfFirst { it is StationItem.Station && it.current }) }
	}

	private fun item(station: RadioStation): StationItem.Station {
		val band = station.band ?: RadioBand.FM
		val am = band == RadioBand.AM
		val current = state.isCurrent(station)
		return StationItem.Station(
			station = station,
			frequency = band.format(station.frequency),
			name = when {
				am -> context.getString(band.unit)
				else -> station.name.ifEmpty { context.getString(R.string.radioNoName) }
			},
			details = if (am) "" else RadioHeadline.genre(station).ifEmpty { context.getString(R.string.radioNoRds) },
			named = !am && station.name.isNotEmpty(),
			current = current,
			playing = current && state.playing,
			favorite = state.isFavorite(station),
		)
	}

	private fun stationCount(count: Int): String = context.resources.getQuantityString(R.plurals.radioStationCount, count, count)

	private companion object {
		const val PROGRESS_STEPS = 1000
		const val DISABLED_ALPHA = 0.4F
	}
}
