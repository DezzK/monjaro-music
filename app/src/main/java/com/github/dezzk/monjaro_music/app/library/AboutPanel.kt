package com.github.dezzk.monjaro_music.app.library

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.StringRes
import com.github.dezzk.monjaro_music.R
import com.github.dezzk.monjaro_music.core.Moirai
import com.github.dezzk.monjaro_music.data.DonationQr
import com.github.dezzk.monjaro_music.databinding.AboutPanelBinding
import kotlin.concurrent.thread

/** Who made the app and where its code lives, with a QR code for tips beside it. */
class AboutPanel(private val binding: AboutPanelBinding) {

	private val context = binding.root.context
	private val qr = DonationQr(context)

	@Volatile
	private var released = false
	private var shownCode: Bitmap? = null
	private var loading = false
	// The page's current code is on screen: opening the panel again asks for nothing.
	private var fresh = false

	/** The installed version, for the card's header. */
	val versionLabel: String = context.getString(R.string.aboutVersion, context.packageManager.getPackageInfo(context.packageName, 0).versionName)

	fun initialize() {
		val inflater = LayoutInflater.from(context)
		val rows = listOf(
			R.string.aboutAuthorLabel to context.getString(R.string.aboutAuthor),
			R.string.aboutOriginLabel to context.getString(R.string.aboutOrigin),
			R.string.aboutSourceLabel to context.getString(R.string.aboutSource),
			R.string.aboutPageLabel to DonationQr.PAGE_URL.removePrefix(HTTPS).removeSuffix("/"),
		)
		for ((label, value) in rows) {
			val row = inflater.inflate(R.layout.about_row, binding.aboutRows, false)
			row.findViewById<TextView>(R.id.aboutRowLabel).setText(label)
			row.findViewById<TextView>(R.id.aboutRowValue).text = value
			binding.aboutRows.addView(row)
		}
	}

	fun release() {
		released = true
	}

	/**
	 * Stacks the tips card above the details, for a card too narrow to hold both in a row. It goes
	 * first so the code is on screen without scrolling.
	 */
	fun useCompactLayout() {
		val content = binding.aboutContent
		content.orientation = LinearLayout.VERTICAL
		content.removeView(binding.tipsCard)
		content.addView(binding.tipsCard, 0, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
			bottomMargin = context.resources.getDimensionPixelSize(R.dimen.aboutColumnGap)
		})
		binding.aboutDetails.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
	}

	/** Shows the kept code at once, if there is one, and asks the page for the current one. */
	fun show() {
		if (fresh || loading) return
		loading = true
		val needsKept = shownCode == null
		if (needsKept) showMessage(R.string.tipsLoading)

		// Its own thread: an unreachable network can hold the download far longer than covers may wait.
		thread(name = THREAD_NAME, isDaemon = true) {
			if (needsKept) qr.kept()?.let { kept -> onMain { if (shownCode == null) showCode(kept) } }
			val downloaded = qr.download()
			onMain {
				loading = false
				fresh = downloaded != null
				when {
					downloaded != null -> showCode(downloaded)
					shownCode == null -> showMessage(R.string.tipsOffline)
				}
			}
		}
	}

	private fun onMain(action: () -> Unit) {
		Moirai.MAIN.post { if (!released) action() }
	}

	private fun showCode(code: Bitmap) {
		shownCode = code
		// A QR code is a few pixels per module: scaled without smoothing its edges stay sharp.
		binding.qrCode.setImageDrawable(BitmapDrawable(context.resources, code).apply { isFilterBitmap = false })
		binding.qrCode.visibility = View.VISIBLE
		binding.qrMessage.visibility = View.GONE
		binding.qrFrame.setBackgroundResource(R.drawable.bg_qr_code)
	}

	private fun showMessage(@StringRes message: Int) {
		binding.qrMessage.setText(message)
		binding.qrMessage.visibility = View.VISIBLE
		binding.qrCode.visibility = View.GONE
		binding.qrFrame.setBackgroundResource(R.drawable.bg_qr_empty)
	}

	companion object {
		private const val HTTPS = "https://"
		private const val THREAD_NAME = "donation-qr"
	}
}
