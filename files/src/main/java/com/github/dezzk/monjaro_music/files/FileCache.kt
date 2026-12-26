package com.github.dezzk.monjaro_music.files

import java.io.File

/**
 * Created by muhammad.mohsen on 11/3/2018
 * The file explorer cache
 */
object FileCache {

	// cache
	private val fileCache = HashMap<String, ArrayList<ExplorerFile>>()
	private val lastModifiedCache = HashMap<String, Long>()

	// cache API
	fun getExplorerFilesByDirectory(f: File): ArrayList<ExplorerFile> {
		val path = f.absolutePath
		var files = fileCache[path]

		// if not cached, or directory was modified more recently than the cache
		if (files == null || f.lastModified() > (lastModifiedCache[path] ?: 0L)) {
			files = ExplorerFile.listExplorerFiles(path)
			// Before the storage permission is granted a folder lists as empty.
			if (f.canRead()) {
				fileCache[path] = files
				lastModifiedCache[path] = f.lastModified()
			}
		}

		return files
	}

	/** Another drive may have taken the path of the one listed before. */
	fun clear() {
		fileCache.clear()
		lastModifiedCache.clear()
	}

	fun getMediaPathsByPath(path: String): List<String> {
		val parentDir = File(path).parentFile ?: return emptyList()
		return getExplorerFilesByDirectory(parentDir).filter { file -> !file.isDirectory }.map { file -> file.absolutePath }
	}
}
