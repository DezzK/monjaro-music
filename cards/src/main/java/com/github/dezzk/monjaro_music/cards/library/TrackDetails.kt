package com.github.dezzk.monjaro_music.cards.library

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import androidx.annotation.WorkerThread
import com.github.dezzk.monjaro_music.cards.R
import java.io.File
import java.text.DecimalFormat
import kotlin.math.roundToInt

/** The technical line under a cover: "MP3 · 320 кбит/с · 44,1 кГц". */
object TrackDetails {

	private const val BITS_PER_KILOBIT = 1000.0
	private const val HERTZ_PER_KILOHERTZ = 1000.0

	@WorkerThread
	fun formatLine(file: File, context: Context): String {
		val parts = mutableListOf(file.extension.uppercase())
		bitrateKbps(file)?.let { parts += context.getString(R.string.bitrateValue, it) }
		sampleRateKhz(file)?.let { parts += context.getString(R.string.sampleRateValue, DecimalFormat("0.#").format(it)) }
		return parts.joinToString(" · ")
	}

	private fun bitrateKbps(file: File): Int? {
		val retriever = MediaMetadataRetriever()
		return try {
			retriever.setDataSource(file.path)
			retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull()
				?.let { (it / BITS_PER_KILOBIT).roundToInt() }
				?.takeIf { it > 0 }
		} catch (_: Exception) {
			null
		} finally {
			retriever.release()
		}
	}

	// MediaMetadataRetriever only reports the sample rate from Android 12, the head unit runs 9.
	private fun sampleRateKhz(file: File): Double? {
		val extractor = MediaExtractor()
		return try {
			extractor.setDataSource(file.path)
			(0 until extractor.trackCount)
				.map { extractor.getTrackFormat(it) }
				.firstOrNull { it.containsKey(MediaFormat.KEY_SAMPLE_RATE) }
				?.getInteger(MediaFormat.KEY_SAMPLE_RATE)
				?.let { it / HERTZ_PER_KILOHERTZ }
		} catch (_: Exception) {
			null
		} finally {
			extractor.release()
		}
	}
}
