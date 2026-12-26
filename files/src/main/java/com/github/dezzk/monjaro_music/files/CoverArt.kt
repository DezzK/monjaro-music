package com.github.dezzk.monjaro_music.files

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.util.Log
import android.util.LruCache
import androidx.annotation.WorkerThread
import java.io.File

/** Finds a track's cover: the picture inside the file, else a cover image next to it. */
object CoverArt {

	enum class Source { EMBEDDED, FOLDER, NONE }

	class Cover(val bitmap: Bitmap?, val source: Source, val folderImageName: String?)

	// Names tried in this order, with any of the extensions, case ignored.
	private val FOLDER_IMAGE_NAMES = listOf("cover", "folder", "front", "albumart", "album")
	private val FOLDER_IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp")
	private const val CACHE_BYTES = 16 * 1024 * 1024

	private val NONE = Cover(null, Source.NONE, null)

	private val cache = object : LruCache<String, Cover>(CACHE_BYTES) {
		override fun sizeOf(key: String, value: Cover): Int = value.bitmap?.byteCount ?: 1
	}

	private fun key(path: String, sizePx: Int) = "$sizePx:$path"

	fun cached(path: String, sizePx: Int): Cover? = cache.get(key(path, sizePx))

	/** Decodes the cover at no less than [sizePx] on its short side. Slow: call it off the main thread. */
	@WorkerThread
	fun load(path: String, sizePx: Int): Cover {
		if (path.isEmpty()) return NONE
		cache.get(key(path, sizePx))?.let { return it }

		val track = File(path)
		val cover = embedded(path, sizePx) ?: folderImage(track, sizePx) ?: NONE
		// "None" about a file that cannot be read says nothing about its cover.
		if (track.canRead()) cache.put(key(path, sizePx), cover)
		return cover
	}

	private fun embedded(path: String, sizePx: Int): Cover? {
		val retriever = MediaMetadataRetriever()
		return try {
			retriever.setDataSource(path)
			val bytes = retriever.embeddedPicture ?: return null
			decode(sizePx) { options -> BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) }
				?.let { Cover(it, Source.EMBEDDED, null) }

		} catch (e: Exception) {
			Log.w("CoverArt", "Cannot read the picture of $path", e)
			null
		} finally {
			retriever.release()
		}
	}

	private fun folderImage(track: File, sizePx: Int): Cover? {
		val candidates = track.parentFile?.listFiles { f -> f.isFile && f.extension.lowercase() in FOLDER_IMAGE_EXTENSIONS } ?: return null
		val image = FOLDER_IMAGE_NAMES.firstNotNullOfOrNull { name ->
			candidates.firstOrNull { it.nameWithoutExtension.equals(name, ignoreCase = true) }
		} ?: return null

		return decode(sizePx) { options -> BitmapFactory.decodeFile(image.path, options) }
			?.let { Cover(it, Source.FOLDER, image.name) }
	}

	// Two passes: read the size, then decode at the largest power-of-two step that still covers sizePx.
	private fun decode(sizePx: Int, decoder: (BitmapFactory.Options) -> Bitmap?): Bitmap? {
		val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
		decoder(bounds)
		if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

		var sample = 1
		while (minOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= sizePx) sample *= 2

		return decoder(BitmapFactory.Options().apply { inSampleSize = sample })
	}
}
