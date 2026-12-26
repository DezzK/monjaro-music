package com.github.dezzk.monjaro_music.app.radio

import android.os.Binder
import android.os.IBinder
import android.os.Parcel
import com.github.dezzk.monjaro_music.api.RadioStation

// The head unit's multimedia app (com.ecarx.multimedia) runs the radio for other apps through its
// RadioAppService. Its interfaces are not published, so the calls are written out by hand here from
// the app's AIDL: the descriptors and the transaction codes must match it exactly.

private const val MANAGER_DESCRIPTOR = "com.tethys.radio.service.IRadioAppManager"
private const val LISTENER_DESCRIPTOR = "com.tethys.radio.service.IRadioAppListener"

/** The radio service's calls, one binder transaction each. Every call blocks until the service answers. */
internal class RadioServiceProxy(private val remote: IBinder) {

	fun registerListener(listener: IBinder) = send(REGISTER_LISTENER) { writeStrongBinder(listener) }
	fun updateStationList() = send(UPDATE_STATION_LIST)
	fun stopScan() = send(STOP_SCAN)
	fun isScanning(): Boolean = ask(IS_SCANNING, read = { readInt() != 0 }) ?: false
	fun seekUp() = send(SEEK_UP)
	fun seekDown() = send(SEEK_DOWN)
	fun stepUp() = send(STEP_UP)
	fun stepDown() = send(STEP_DOWN)
	fun pause() = send(PAUSE)
	fun play() = send(PLAY)
	fun isPlaying(): Boolean = ask(IS_PLAY, read = { readInt() != 0 }) ?: false
	fun switchToAm() = send(SWITCH_SOURCE_TO_AM)
	fun switchToFm() = send(SWITCH_SOURCE_TO_FM)
	fun currentStation(): RadioStation? = ask(GET_CURRENT_MODEL_INFO, read = { readOptionalStation() })
	fun stations(): List<RadioStation> = ask(GET_STATION_LIST, read = { readStations() }).orEmpty()
	fun favorites(): List<RadioStation> = ask(GET_PRESET_LIST, read = { readStations() }).orEmpty()
	fun addCurrentFavorite() = send(ADD_CURRENT_PRESETS)
	fun addFavorite(station: RadioStation) = send(ADD_PRESETS) { writeStation(station) }
	fun removeCurrentFavorite() = send(REMOVE_CURRENT_PRESETS)
	fun removeFavorite(station: RadioStation) = send(REMOVE_CURRENT_PRESETS_BY_INFO) { writeStation(station) }
	fun tuneToFm(frequency: Int) = send(TUNE_TO_FM) { writeInt(frequency) }
	fun tuneToAm(frequency: Int) = send(TUNE_TO_AM) { writeInt(frequency) }
	fun cancelAnnouncement() = send(CANCEL_ANNOUNCEMENT)

	/** A call that returns nothing. */
	private fun send(code: Int, write: Parcel.() -> Unit = {}) {
		ask(code, write) { }
	}

	/** A call that returns a value; null when the service does not know the code. */
	private fun <T> ask(code: Int, write: Parcel.() -> Unit = {}, read: Parcel.() -> T): T? {
		val data = Parcel.obtain()
		val reply = Parcel.obtain()
		try {
			data.writeInterfaceToken(MANAGER_DESCRIPTOR)
			data.write()
			if (!remote.transact(code, data, reply, 0)) return null
			reply.readException()
			return reply.read()
		} finally {
			reply.recycle()
			data.recycle()
		}
	}

	private fun Parcel.writeStation(station: RadioStation) {
		writeInt(PRESENT)
		station.writeToParcel(this, 0)
	}

	// The transaction codes of IRadioAppManager. Only the calls the app makes are listed.
	private companion object {
		const val REGISTER_LISTENER = 1
		const val UPDATE_STATION_LIST = 3
		const val STOP_SCAN = 6
		const val IS_SCANNING = 7
		const val SEEK_UP = 9
		const val SEEK_DOWN = 10
		const val STEP_UP = 11
		const val STEP_DOWN = 12
		const val PAUSE = 13
		const val PLAY = 14
		const val IS_PLAY = 18
		const val SWITCH_SOURCE_TO_AM = 19
		const val SWITCH_SOURCE_TO_FM = 20
		const val GET_CURRENT_MODEL_INFO = 21
		const val GET_STATION_LIST = 22
		const val GET_PRESET_LIST = 24
		const val ADD_CURRENT_PRESETS = 26
		const val ADD_PRESETS = 27
		const val REMOVE_CURRENT_PRESETS = 28
		const val REMOVE_CURRENT_PRESETS_BY_INFO = 29
		const val TUNE_TO_FM = 48
		const val TUNE_TO_AM = 49
		const val CANCEL_ANNOUNCEMENT = 50
	}
}

/**
 * What the radio service reports to the app. The service calls in on a binder thread and waits for
 * the answer, so an implementation must hand the news over to another thread and return at once.
 */
internal abstract class RadioListenerBinder : Binder() {

	abstract fun onStationListChanged(stations: List<RadioStation>)
	abstract fun onFavoritesChanged(favorites: List<RadioStation>)
	abstract fun onStationChanged(station: RadioStation)
	abstract fun onPlay()
	abstract fun onPause()
	abstract fun onAnnouncementShown(text: String)
	abstract fun onAnnouncementClosed()
	abstract fun onScanChanged(scanning: Boolean)

	override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
		if (code == INTERFACE_TRANSACTION) {
			reply?.writeString(LISTENER_DESCRIPTOR)
			return true
		}
		if (code !in ON_STATION_LIST_CHANGED..ON_SCAN_CHANGE) return super.onTransact(code, data, reply, flags)

		data.enforceInterface(LISTENER_DESCRIPTOR)
		when (code) {
			ON_STATION_LIST_CHANGED -> onStationListChanged(data.readStations())
			ON_UPDATE_FAVORITE_LIST -> onFavoritesChanged(data.readStations())
			ON_UPDATE_RADIO_INFO_CHANGED -> data.readOptionalStation()?.let(::onStationChanged)
			ON_PLAY -> onPlay()
			ON_PAUSE -> onPause()
			ON_SHOW_ANNOUNCEMENT_DIALOG -> onAnnouncementShown(data.readString().orEmpty())
			ON_CLOSE_ANNOUNCEMENT_DIALOG -> onAnnouncementClosed()
			ON_SCAN_CHANGE -> onScanChanged(data.readInt() != 0)
		}
		reply?.writeNoException()
		return true
	}

	// The transaction codes of IRadioAppListener, which uses all eight.
	private companion object {
		const val ON_STATION_LIST_CHANGED = 1
		const val ON_UPDATE_FAVORITE_LIST = 2
		const val ON_UPDATE_RADIO_INFO_CHANGED = 3
		const val ON_PLAY = 4
		const val ON_PAUSE = 5
		const val ON_SHOW_ANNOUNCEMENT_DIALOG = 6
		const val ON_CLOSE_ANNOUNCEMENT_DIALOG = 7
		const val ON_SCAN_CHANGE = 8
	}
}

// A parcelable written by AIDL comes with a leading int: 1 when it follows, 0 for null.
private const val PRESENT = 1

private fun Parcel.readOptionalStation(): RadioStation? = if (readInt() == PRESENT) RadioStation.readFrom(this) else null

/** A list written with writeTypedList: its size (-1 for null), then each item as an optional parcelable. */
private fun Parcel.readStations(): List<RadioStation> {
	val size = readInt()
	if (size < 0) return emptyList()
	return List(size) { readOptionalStation() }.filterNotNull()
}
