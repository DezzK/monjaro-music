package com.github.dezzk.monjaro_music.radio

/** What the app knows about the radio. [Radio] keeps the current one and hands out copies. */
data class RadioState(
	val connection: Connection = Connection.IDLE,
	/** What the tuner is on, or null before the service has said. */
	val station: RadioStation? = null,
	val playing: Boolean = false,
	/** The service's own scan, which stops on each station for a few seconds. */
	val scanning: Boolean = false,
	/** The app asked for a fresh station list and waits for it. */
	val refreshing: Boolean = false,
	/** The stations found on the current band. */
	val stations: List<RadioStation> = emptyList(),
	/** The favorites of the current band, shared with the head unit's own radio app. */
	val favorites: List<RadioStation> = emptyList(),
	/** The kind of a traffic or news announcement on the air, as the service names it. */
	val announcement: String? = null,
	/** Where the running seek started, so the scale can shade the stretch it has covered. */
	val seekFrom: Int? = null,
	/** The way the app sent the running seek; null for a seek someone else started. */
	val seekUp: Boolean? = null,
) {
	enum class Connection {
		/** Nothing asked for the radio yet. */
		IDLE,
		CONNECTING,
		CONNECTED,
		/** The service is missing or did not answer in time. */
		UNAVAILABLE,
	}

	/** The station the tuner is on, if it is on a band this tuner has. */
	val tuned: RadioStation? get() = station?.takeIf { it.band != null }

	/** The band on the air; FM until the service reports a station. */
	val band: RadioBand get() = tuned?.band ?: RadioBand.FM

	val seeking: Boolean get() = station?.seeking == true

	fun isCurrent(station: RadioStation): Boolean = this.station?.sameAs(station) == true

	fun isFavorite(station: RadioStation): Boolean = favorites.any { it.sameAs(station) }

	/** A fresh station list can be asked for: the service is there and the last refresh has ended. */
	val canRefresh: Boolean get() = connection == Connection.CONNECTED && !refreshing

	/** The head unit's radio app takes no more favorites per band than this; the service itself does not check. */
	val favoritesFull: Boolean get() = favorites.size >= FAVORITES_MAX

	/**
	 * The tuner moved. A seek that starts here remembers where it began, and one that ends forgets
	 * that and its way. The way the app sent stays until then: the service may report the old
	 * station once more before the seek starts.
	 */
	fun withStation(next: RadioStation): RadioState = copy(
		station = next,
		seekFrom = if (next.seeking) seekFrom ?: station?.frequency ?: next.frequency else null,
		seekUp = if (seeking && !next.seeking) null else seekUp,
	)

	/** A new station list ends the refresh the app asked for. */
	fun withStations(next: List<RadioStation>): RadioState = copy(stations = next, refreshing = false)

	companion object {
		const val FAVORITES_MAX = 30
	}
}
