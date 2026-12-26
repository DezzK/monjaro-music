package com.github.dezzk.monjaro_music.app.remote

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.os.RemoteCallbackList
import com.github.dezzk.monjaro_music.api.IRadioListener
import com.github.dezzk.monjaro_music.api.IRadioService
import com.github.dezzk.monjaro_music.api.RadioBand
import com.github.dezzk.monjaro_music.api.RadioState
import com.github.dezzk.monjaro_music.api.RadioStation
import com.github.dezzk.monjaro_music.api.RadioTuner
import com.github.dezzk.monjaro_music.api.named
import com.github.dezzk.monjaro_music.api.toReport
import com.github.dezzk.monjaro_music.app.MusicApp

/**
 * The radio for other apps, the way [PlayerApiService] is for the music. They connect through
 * [RadioClient][com.github.dezzk.monjaro_music.api.RadioClient].
 */
class RadioApiService : Service(), RadioTuner.Listener {

	private lateinit var radio: RadioTuner
	private val clients = RemoteCallbackList<IRadioListener>()

	override fun onCreate() {
		super.onCreate()
		radio = MusicApp.of(this).radio
		radio.addListener(this)
	}

	override fun onDestroy() {
		radio.removeListener(this)
		clients.kill()
		super.onDestroy()
	}

	override fun onBind(intent: Intent): IBinder = binder

	override fun onRadioChanged(state: RadioState) {
		val report = state.toReport()
		clients.sendToAll { it.onRadio(report) }
	}

	private val binder = object : IRadioService.Stub() {
		override fun addListener(listener: IRadioListener) = onMain {
			clients.register(listener)
			listener.trySend { it.onRadio(radio.state.toReport()) }
			// A screen that opens on the radio asks for it before its app has reached this service.
			radio.connect()
		}

		override fun removeListener(listener: IRadioListener) = onMain { clients.unregister(listener) }

		override fun connect() = onMain { radio.connect() }
		override fun reconnect() = onMain { radio.reconnect() }
		override fun play() = onMain { radio.play() }
		override fun pause() = onMain { radio.pause() }
		override fun seek(up: Boolean) = onMain { radio.seek(up) }
		override fun step(up: Boolean) = onMain { radio.step(up) }
		override fun switchBand(band: String) = onMain { named<RadioBand>(band)?.let(radio::switchBand) }
		override fun tune(station: RadioStation) = onMain { radio.tune(station) }
		override fun refreshStations() = onMain { radio.refreshStations() }
		override fun stopScan() = onMain { radio.stopScan() }
		override fun toggleFavorite(station: RadioStation) = onMain { radio.toggleFavorite(station) }
		override fun cancelAnnouncement() = onMain { radio.cancelAnnouncement() }
	}
}
