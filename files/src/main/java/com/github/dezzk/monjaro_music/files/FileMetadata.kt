package com.github.dezzk.monjaro_music.files

import android.content.Context
import android.media.MediaMetadataRetriever
import android.util.Log
import com.github.dezzk.monjaro_music.api.Chapter
import com.github.dezzk.monjaro_music.files.chapters.ChapterReader
import java.io.File

/** What the player shows about a track. [title] falls back to the file name, [album] to the folder name. */
data class TrackMetadata(
	val title: String,
	val artist: String,
	val album: String,
	val duration: Long,
	val chapters: List<Chapter>,
)

/**
 * Reads track tags once and keeps them in the SQLite cache, keyed by path and size.
 * Chapters come from [ChapterReader]: Android's retriever does not see them.
 */
object FileMetadata {
	private val retriever = MediaMetadataRetriever()
	private lateinit var metadataCache: MetadataCache

	internal fun initialize(applicationContext: Context) {
		if (::metadataCache.isInitialized) return
		metadataCache = MetadataCache(applicationContext)
	}

	fun getCachedMetadata(file: File): TrackMetadata? {
		if (!::metadataCache.isInitialized) return null
		return metadataCache.getCachedMetadata(file.absolutePath, file.length())
	}

	/** Reads the file's tags. A file the retriever cannot open still gets a title from its name. */
	fun retrieveMetadata(file: File): TrackMetadata {
		val fallbackAlbum = file.parentFile?.name ?: ""
		val tags = try {
			synchronized(retriever) {
				retriever.setDataSource(file.path)
				TrackMetadata(
					title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.trim()?.ifEmpty { null }
						?: file.nameWithoutExtension,
					artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.trim() ?: "",
					album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.trim()?.ifEmpty { null }
						?: fallbackAlbum,
					duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L,
					chapters = emptyList(),
				)
			}
		} catch (e: Exception) {
			Log.w("FileMetadata", "Cannot read tags of ${file.path}", e)
			TrackMetadata(file.nameWithoutExtension, "", fallbackAlbum, 0L, emptyList())
		}

		return tags.copy(chapters = ChapterList.from(ChapterReader.read(file), tags.duration))
	}

	fun cacheMetadata(file: File, metadata: TrackMetadata) {
		if (::metadataCache.isInitialized) {
			metadataCache.saveMetadataToCache(file.absolutePath, file.length(), metadata)
		}
	}

	fun getMetadata(file: File): TrackMetadata {
		getCachedMetadata(file)?.let { return it }

		val metadata = retrieveMetadata(file)
		// Without the storage permission, or with the drive gone, the tags are still to be read one day.
		if (file.canRead()) cacheMetadata(file, metadata)
		return metadata
	}
}
