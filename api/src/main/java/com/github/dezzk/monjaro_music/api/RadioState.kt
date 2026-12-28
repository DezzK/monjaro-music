package com.github.dezzk.monjaro_music.api

/** What is known about the radio now, see [RadioTuner]. */
data class RadioState(
	val connection: Connection = Connection.IDLE,
	/** What the tuner is on, or null before the service has said. */
	val station: RadioStation? = null,
	/** The service's last word on whether it plays: a report, or the answer when asked. */
	val playing: Boolean = false,
	/** How many play and pause reports the service has sent, to tell when an answer is older than one. */
	val playReports: Int = 0,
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

	/** An unstarred station can only be starred while there is room for one more. */
	fun canToggleFavorite(station: RadioStation): Boolean = isFavorite(station) || !favoritesFull

	/** The service is there and does not play: a play/pause press means "play". */
	val stopped: Boolean get() = connection == Connection.CONNECTED && !playing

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

	/** The service reported that the radio started or stopped. */
	fun withPlaying(next: Boolean): RadioState = copy(playing = next, playReports = playReports + 1)

	/**
	 * The service answered whether it plays, asked when it had sent [askedAt] reports. The service
	 * reports a start every time, but a phone call can silence the radio without a report. So only
	 * a "no" counts, unless the start may have come before the app listened ([yesCounts]), and only
	 * when no report came while the question was on its way.
	 */
	fun withPlayingAnswer(playing: Boolean, askedAt: Int, yesCounts: Boolean = false): RadioState =
		if (askedAt != playReports || (playing && !yesCounts)) this else copy(playing = playing)

	/** The service is not there yet, or not any more, and the radio is silent without it. */
	fun connecting(): RadioState = copy(connection = Connection.CONNECTING, playing = false)

	/** A new station list ends the refresh the app asked for. */
	fun withStations(next: List<RadioStation>): RadioState = copy(stations = next, refreshing = false)

	companion object {
		const val FAVORITES_MAX = 30
	}
}
