package com.github.dezzk.monjaro_music.app.library

import com.github.dezzk.monjaro_music.core.Moirai
import com.github.dezzk.monjaro_music.data.files.ExplorerFile
import com.github.dezzk.monjaro_music.data.files.FileMetadata
import com.github.dezzk.monjaro_music.data.files.TrackMetadata
import java.io.File
import java.util.concurrent.Executors

/**
 * What the list shows about files it has not read yet: track tags and how much a folder holds.
 * Reads them on a worker thread and calls [onChanged] on the main thread, at most once per frame.
 * Call everything else from the main thread.
 */
class TrackInfoCache(private val onChanged: () -> Unit) {

	data class FolderCounts(val folders: Int, val tracks: Int)

	private val metadata = HashMap<String, TrackMetadata>()
	private val counts = HashMap<String, FolderCounts>()
	private val pending = HashSet<String>()
	// Paths the SQLite cache had nothing for: asked once, then left to the worker.
	private val uncached = HashSet<String>()
	private val worker = Executors.newSingleThreadExecutor()
	private var changePosted = false

	/** The tags if known: from memory, else from the SQLite cache. Never reads the file. */
	fun metadata(path: String): TrackMetadata? {
		metadata[path]?.let { return it }
		if (path in uncached) return null

		val cached = FileMetadata.getCachedMetadata(File(path))
		if (cached == null) uncached.add(path) else metadata[path] = cached
		return cached
	}

	fun counts(dir: File): FolderCounts? = counts[dir.absolutePath]

	/** Reads, in the background, the tags of the [tracks] not known yet. */
	fun requestMetadata(tracks: List<String>) =
		fetch(tracks.filter { metadata(it) == null }, { FileMetadata.getMetadata(File(it)) }) { path, m -> metadata[path] = m }

	/** Counts, in the background, the subfolders and tracks of [dirs] not counted yet. */
	fun requestCounts(dirs: List<File>) =
		fetch(dirs.map { it.absolutePath }.filter { counts[it] == null }, ::countChildren) { path, c -> counts[path] = c }

	// Reads each key not already on its way on the worker, then stores the result on the main thread.
	private fun <T> fetch(keys: List<String>, read: (String) -> T, store: (String, T) -> Unit) {
		val missing = keys.filter { pending.add(it) }
		if (missing.isEmpty()) return

		worker.execute {
			for (key in missing) {
				if (Thread.currentThread().isInterrupted) return@execute // released: the screen is gone
				val value = read(key)
				Moirai.MAIN.post {
					pending.remove(key)
					store(key, value)
					changed()
				}
			}
		}
	}

	private fun countChildren(path: String): FolderCounts {
		val children = File(path).listFiles { f -> !f.isHidden && (f.isDirectory || ExplorerFile.isTrackName(f.name)) } ?: emptyArray()
		return FolderCounts(children.count { it.isDirectory }, children.count { !it.isDirectory })
	}

	/** Forgets folder counts, for a folder whose files just changed. */
	fun forgetCounts() {
		counts.clear()
	}

	fun release() {
		worker.shutdownNow()
	}

	private fun changed() {
		if (changePosted) return
		changePosted = true
		Moirai.MAIN.post {
			changePosted = false
			onChanged()
		}
	}
}
