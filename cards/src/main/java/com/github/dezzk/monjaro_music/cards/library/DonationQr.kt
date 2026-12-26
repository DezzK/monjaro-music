package com.github.dezzk.monjaro_music.cards.library

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * The QR code for tips. The repository holds only a placeholder: the Pages workflow writes the real
 * code next to the About page when it publishes it, and the app downloads it from there. The last
 * download is kept, so the code still shows without internet.
 *
 * Both calls block, the download for as long as the network takes: run them off the main thread and
 * off [com.github.dezzk.monjaro_music.files.Moirai.BG], which decodes covers.
 */
class DonationQr(context: Context) {

	private val keptFile = File(context.filesDir, FILE_NAME)

	/** The code from the last successful download, if there was one. */
	fun kept(): Bitmap? = if (keptFile.isFile) BitmapFactory.decodeFile(keptFile.path) else null

	/** The code as the page has it now, or null when the page cannot be reached or sends no picture. */
	fun download(): Bitmap? {
		val bytes = try {
			fetch()
		} catch (e: IOException) {
			null
		} ?: return null
		val code = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
		keep(bytes)
		return code
	}

	private fun fetch(): ByteArray? {
		val connection = URL(PAGE_URL + FILE_NAME).openConnection() as HttpURLConnection
		connection.connectTimeout = TIMEOUT_MS
		connection.readTimeout = TIMEOUT_MS
		try {
			if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
			return connection.inputStream.use { it.readAtMost(MAX_BYTES) }
		} finally {
			connection.disconnect()
		}
	}

	// Written aside and renamed, so a write cut short never replaces a good code. A code that could
	// not be written still shows this time.
	private fun keep(bytes: ByteArray) {
		val partial = File(keptFile.path + PARTIAL_SUFFIX)
		try {
			partial.writeBytes(bytes)
			partial.renameTo(keptFile)
		} catch (e: IOException) {
			partial.delete()
		}
	}

	private fun InputStream.readAtMost(limit: Int): ByteArray? {
		val out = ByteArrayOutputStream()
		val buffer = ByteArray(BUFFER_SIZE)
		while (true) {
			val read = read(buffer)
			if (read < 0) return out.toByteArray()
			out.write(buffer, 0, read)
			if (out.size() > limit) return null
		}
	}

	companion object {
		/** The About page. The Pages workflow publishes the docs folder there. */
		const val PAGE_URL = "https://dezzk.github.io/monjaro-music/"

		/** The code's name, both next to the page and in the app's files. The workflow writes the same name. */
		const val FILE_NAME = "donate_qr.png"

		private const val PARTIAL_SUFFIX = ".part"
		private const val TIMEOUT_MS = 10_000
		// A QR code is a few kilobytes; anything far bigger is not one.
		private const val MAX_BYTES = 512 * 1024
		private const val BUFFER_SIZE = 8 * 1024
	}
}
