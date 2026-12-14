package com.github.dezzk.monjaro_music.data.files

import android.content.Context
import com.github.dezzk.monjaro_music.R
import java.io.File

/** Storage the player can browse: the internal memory and any mounted USB drive or card. */
object StorageVolumes {

	data class Volume(val root: File, val internal: Boolean)

	// /storage/self links back to the user's own storage; listing it would show internal memory twice.
	private const val SELF_LINK = "self"
	private const val EMULATED = "/storage/emulated"

	fun list(): List<Volume> {
		val volumes = ExplorerFile.listExplorerFiles(ExplorerFile.ACTUAL_ROOT)
			.filter { it.isDirectory && it.name != SELF_LINK }
			.map { if (it.absolutePath == EMULATED) Volume(File(ExplorerFile.ROOT), true) else Volume(it, false) }
			.distinctBy { it.root.absolutePath }

		val internal = volumes.filter { it.internal }.ifEmpty { listOf(Volume(File(ExplorerFile.ROOT), true)) }
		return internal + volumes.filter { !it.internal }
	}

	/** The volume [dir] lies on, or null above them all (/storage itself). */
	fun volumeOf(dir: File, volumes: List<Volume>): Volume? =
		volumes.filter { dir.absolutePath == it.root.absolutePath || dir.absolutePath.startsWith(it.root.absolutePath + "/") }
			.maxByOrNull { it.root.absolutePath.length }

	fun label(volume: Volume, volumes: List<Volume>, context: Context): String {
		if (volume.internal) return context.getString(R.string.internalStorage)

		val external = volumes.filter { !it.internal }
		return if (external.size > 1) context.getString(R.string.usbStorageNumbered, external.indexOf(volume) + 1)
		else context.getString(R.string.usbStorage)
	}
}
