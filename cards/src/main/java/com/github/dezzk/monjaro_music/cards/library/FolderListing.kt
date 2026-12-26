package com.github.dezzk.monjaro_music.cards.library

import android.content.Context
import com.github.dezzk.monjaro_music.cards.R
import com.github.dezzk.monjaro_music.files.FileCache
import com.github.dezzk.monjaro_music.files.StorageVolumes
import java.io.File

/**
 * The folder the library shows and where it sits: on which drive, under which folders. Above the
 * drives (the /storage folder itself) it lists the drives.
 */
class FolderListing {

	var directory: File = File("/")
		private set
	var volumes: List<StorageVolumes.Volume> = emptyList()
		private set
	var entries: List<File> = emptyList()
		private set

	private var volume: StorageVolumes.Volume? = null

	/** Above the drives: the list shows the drives themselves. */
	val isAtTop: Boolean
		get() = volume == null

	val isAtVolumeRoot: Boolean
		get() = volume?.root?.absolutePath == directory.absolutePath

	fun open(dir: File) {
		directory = dir
		volumes = StorageVolumes.list()
		volume = StorageVolumes.volumeOf(dir, volumes)
		entries = if (volume == null) volumes.map { it.root } else FileCache.getExplorerFilesByDirectory(dir)
	}

	fun reload() = open(directory)

	fun tracks(): List<String> = entries.filter { !it.isDirectory }.map { it.absolutePath }

	fun folders(): List<File> = entries.filter { it.isDirectory }

	/** The folder to go back to, or null at a drive's root and above. */
	fun parent(): File? = if (isAtTop || isAtVolumeRoot) null else directory.parentFile

	/** The drive's root and the folders between it and the current one, both ends excluded. */
	fun ancestors(): List<File> {
		val root = volume?.root ?: return emptyList()
		if (isAtVolumeRoot) return emptyList()

		val chain = generateSequence(directory.parentFile) { it.parentFile }
			.takeWhile { it.absolutePath.length > root.absolutePath.length }
			.toList()
			.reversed()
		return listOf(root) + chain
	}

	/** A drive's root goes by the drive's name; any other folder by its own. */
	fun label(dir: File, context: Context): String {
		val drive = volumes.firstOrNull { it.root.absolutePath == dir.absolutePath }
		return if (drive != null) driveName(drive, context) else dir.name
	}

	/** "Память устройства" or "USB-накопитель"; several USB drives are numbered. */
	private fun driveName(drive: StorageVolumes.Volume, context: Context): String {
		if (drive.internal) return context.getString(R.string.internalStorage)

		val external = volumes.filter { !it.internal }
		return if (external.size > 1) context.getString(R.string.usbStorageNumbered, external.indexOf(drive) + 1)
		else context.getString(R.string.usbStorage)
	}

	fun title(context: Context): String =
		if (isAtTop) context.getString(R.string.storages) else label(directory, context)
}
