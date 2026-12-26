package com.github.dezzk.monjaro_music.app.player

import android.content.SharedPreferences
import com.github.dezzk.monjaro_music.api.PlayQueueState
import com.github.dezzk.monjaro_music.api.RepeatMode
import com.github.dezzk.monjaro_music.files.FileCache
import java.util.Collections
import java.util.concurrent.ThreadLocalRandom

/**
 * The play queue: the tracks to play in order, which one plays now, and the shuffle and repeat
 * modes. It is saved after every change, so it survives a restart.
 */
class PlayQueue(private val preferences: SharedPreferences) {

	private val tracks: ArrayList<String> = ArrayList(load(preferences.getString(SavedState.Key.PLAYLIST, null)))

	/** See [PlayQueueState.index]. */
	var index: Int = 0
		private set(value) {
			field = value
			shown = null
		}

	// The track that plays now, which may no longer be in the queue.
	private var currentPath: String? = null

	// Made anew only after a change, so whoever shows the queue can tell that nothing has changed.
	private var shown: PlayQueueState? = null
	val state: PlayQueueState
		get() = shown ?: PlayQueueState(items, index, shuffle, repeat, peekNext()).also { shown = it }

	val items: List<String>
		get() = tracks.toList()

	val size: Int
		get() = tracks.size

	// Saved by its place in RepeatMode.
	var repeat: RepeatMode
		get() = RepeatMode.entries.getOrElse(preferences.getInt(SavedState.Key.REPEAT, 0)) { RepeatMode.OFF }
		private set(value) {
			preferences.put(SavedState.Key.REPEAT, value.ordinal)
			shown = null
		}

	var shuffle: Boolean
		get() = preferences.getBoolean(SavedState.Key.SHUFFLE, false)
		private set(value) {
			preferences.put(SavedState.Key.SHUFFLE, value)
			shown = null
		}

	/** The whole folder of [trackPath], starting from it, so every track of the folder plays once. */
	fun playFolderFrom(trackPath: String) {
		val folder = FileCache.getMediaPathsByPath(trackPath).toMutableList()
		Collections.rotate(folder, -folder.indexOf(trackPath).coerceAtLeast(0))
		replace(folder)
	}

	fun replace(items: List<String>) {
		tracks.clear()
		tracks.addAll(items)
		index = 0
		save()
	}

	/** Adds [items] to the end, leaving out the ones already queued. */
	fun append(items: List<String>) {
		tracks.addAll(items.filter { !tracks.contains(it) })
		save()
	}

	fun remove(paths: Collection<String>) {
		for (path in paths) {
			val position = tracks.indexOf(path)
			if (position < 0) continue

			tracks.removeAt(position)
			// The track after a removed current one moves into its place, so step back to land on it next.
			if (position <= index) index--
		}
		save()
	}

	/** Leaves only the current track, if it is still queued. */
	fun clearUpcoming() {
		val current = currentPath?.takeIf { tracks.contains(it) }
		tracks.clear()
		if (current != null) tracks.add(current)
		index = if (current != null) 0 else -1
		save()
	}

	fun contains(track: String): Boolean = tracks.contains(track)

	fun isEmpty() = tracks.isEmpty()

	fun getTrackByIndex(index: Int): String? = tracks.getOrNull(index)

	/** Points the queue at [currentTrackPath]; -1 if it is not queued (deleted, for one). */
	fun setTrack(currentTrackPath: String) {
		currentPath = currentTrackPath
		index = tracks.indexOf(currentTrackPath)
	}

	fun getPreviousTrack(): String? {
		if (tracks.isEmpty()) return null

		index = when {
			shuffle -> randomOtherIndex()
			index > 0 -> index - 1
			else -> tracks.size - 1
		}
		return tracks.getOrNull(index)
	}

	/** [onComplete]: the track ended on its own rather than through "next"; at the queue's end that stops playback. */
	fun getNextTrack(onComplete: Boolean): String? {
		if (tracks.isEmpty()) return null

		when {
			shuffle -> index = randomOtherIndex()
			repeat == RepeatMode.ONE && onComplete -> return tracks.getOrNull(index)
			repeat == RepeatMode.OFF && onComplete && index + 1 >= tracks.size -> {
				index = 0
				return null
			}
			else -> index = (index + 1) % tracks.size
		}
		return tracks.getOrNull(index)
	}

	/** What [getNextTrack] would play once this track ends, or null when it can't say (shuffle) or nothing follows. */
	fun peekNext(): String? {
		if (tracks.isEmpty() || shuffle) return null
		return when {
			repeat == RepeatMode.ONE -> tracks.getOrNull(index)
			index + 1 < tracks.size -> tracks[index + 1]
			repeat == RepeatMode.ALL -> tracks.first()
			else -> null
		}
	}

	// Shuffle never picks the track that is playing, unless it is the only one.
	private fun randomOtherIndex(): Int {
		if (tracks.size < 2) return 0
		if (index !in tracks.indices) return ThreadLocalRandom.current().nextInt(0, tracks.size)
		val pick = ThreadLocalRandom.current().nextInt(0, tracks.size - 1)
		return if (index in 0..pick) pick + 1 else pick
	}

	fun toggleShuffle() {
		shuffle = !shuffle
	}

	fun cycleRepeatMode() {
		repeat = RepeatMode.entries[(repeat.ordinal + 1) % RepeatMode.entries.size]
	}

	private fun save() {
		shown = null
		// Every saved queue ends with a separator, so even a single track reads back as the new format.
		preferences.put(SavedState.Key.PLAYLIST, tracks.joinToString(SEPARATOR, postfix = SEPARATOR))
	}

	private fun load(saved: String?): List<String> {
		if (saved.isNullOrEmpty()) return emptyList()
		// Queues saved before 2026-12 used ";", which file names may contain.
		val separator = if (saved.contains(SEPARATOR)) SEPARATOR else LEGACY_SEPARATOR
		// The preferences file indents the closing tag after a value that ends in a line break, and
		// that indentation reads back as part of the value, so blank entries are not tracks.
		return saved.split(separator).filter { it.isNotBlank() }
	}

	companion object {
		private const val SEPARATOR = "\n"
		private const val LEGACY_SEPARATOR = ";"
	}
}
