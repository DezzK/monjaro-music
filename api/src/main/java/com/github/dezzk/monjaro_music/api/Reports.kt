package com.github.dezzk.monjaro_music.api

// The state of the player and the radio, taken apart for the trip to another app and put together
// there. The two apps are updated apart: a name this side does not know reads as the default.

fun Track.toReport() = TrackReport().also {
	it.path = path
	it.title = title
	it.artist = artist
	it.album = album
	it.duration = duration
	it.chapterStarts = LongArray(chapters.size) { i -> chapters[i].startTime }
	it.chapterTitles = Array(chapters.size) { i -> chapters[i].title }
}

fun TrackReport.toTrack() = Track(
	path = path,
	title = title,
	artist = artist,
	album = album,
	duration = duration,
	chapters = chapterStarts.zip(chapterTitles).mapIndexed { i, (start, title) -> Chapter(i, start, title) },
)

fun PlayQueueState.toReport() = QueueReport().also {
	it.tracks = PathList(tracks)
	it.index = index
	it.shuffle = shuffle
	it.repeat = repeat.name
	it.next = next
}

fun QueueReport.toQueue() = PlayQueueState(
	tracks = tracks.paths,
	index = index,
	shuffle = shuffle,
	repeat = named<RepeatMode>(repeat) ?: RepeatMode.OFF,
	next = next,
)

fun PlayerState.toReport() = PlayerReport().also {
	it.playing = playing
	it.position = position
	it.speed = speed
	it.skipSeconds = skipSeconds
	it.sleepMinutes = sleepTimer?.minutes ?: 0
	it.sleepMillisLeft = sleepTimer?.millisLeft ?: 0L
	it.radioShown = radioShown
}

fun PlayerReport.toState(track: Track, queue: PlayQueueState) = PlayerState(
	track = track,
	playing = playing,
	position = position,
	queue = queue,
	speed = speed,
	skipSeconds = skipSeconds,
	sleepTimer = if (sleepMinutes > 0) SleepTimerState(sleepMinutes, sleepMillisLeft) else null,
	radioShown = radioShown,
)

fun RadioState.toReport() = RadioReport().also {
	it.connection = connection.name
	it.station = station
	it.playing = playing
	it.scanning = scanning
	it.refreshing = refreshing
	it.stations = stations
	it.favorites = favorites
	it.announcement = announcement
	it.seekFrom = seekFrom ?: 0
	it.seekWay = when (seekUp) {
		true -> 1
		false -> -1
		null -> 0
	}
}

/** Without [RadioState.playReports], which only the radio's owner needs. */
fun RadioReport.toState() = RadioState(
	connection = named<RadioState.Connection>(connection) ?: RadioState.Connection.IDLE,
	station = station,
	playing = playing,
	scanning = scanning,
	refreshing = refreshing,
	stations = stations,
	favorites = favorites,
	announcement = announcement,
	seekFrom = seekFrom.takeIf { it != 0 },
	seekUp = when (seekWay) {
		1 -> true
		-1 -> false
		else -> null
	},
)

/** The constant called [name], or null if this app does not know it. */
inline fun <reified E : Enum<E>> named(name: String?): E? = enumValues<E>().firstOrNull { it.name == name }
