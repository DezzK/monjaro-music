package com.github.dezzk.monjaro_music.api

import android.content.Context
import java.util.concurrent.CopyOnWriteArrayList

/** The radio Monjaro Music runs, for another app. While it is not connected, neither is the radio. */
class RadioClient(context: Context) : ServiceClient<IRadioService>(context, ACTION, IRadioService.Stub::asInterface), RadioTuner {

	private val listeners = CopyOnWriteArrayList<RadioTuner.Listener>()

	override var state = RadioState()
		private set(value) {
			if (field == value) return
			field = value
			listeners.forEach { it.onRadioChanged(value) }
		}

	private val reports = object : IRadioListener.Stub() {
		override fun onRadio(radio: RadioReport) = onMain { state = radio.toState() }
	}

	override fun IRadioService.subscribe() = addListener(reports)
	override fun IRadioService.unsubscribe() = removeListener(reports)

	override fun onLost() {
		state = RadioState()
	}

	override fun addListener(listener: RadioTuner.Listener) {
		listeners.add(listener)
		listener.onRadioChanged(state)
	}

	override fun removeListener(listener: RadioTuner.Listener) {
		listeners.remove(listener)
	}

	override fun connect() = request { connect() }
	override fun reconnect() = request { reconnect() }
	override fun play() = request { play() }
	override fun pause() = request { pause() }
	override fun seek(up: Boolean) = request { seek(up) }
	override fun step(up: Boolean) = request { step(up) }
	override fun switchBand(band: RadioBand) = request { switchBand(band.name) }
	override fun tune(station: RadioStation) = request { tune(station) }
	override fun refreshStations() = request { refreshStations() }
	override fun stopScan() = request { stopScan() }
	override fun toggleFavorite(station: RadioStation) = request { toggleFavorite(station) }
	override fun cancelAnnouncement() = request { cancelAnnouncement() }

	companion object {
		/** The service's action; the app's ApiManifestTest pins it to the manifest. */
		const val ACTION = "com.github.dezzk.monjaro_music.api.RADIO"
	}
}
