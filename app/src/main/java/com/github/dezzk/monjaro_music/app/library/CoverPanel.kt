package com.github.dezzk.monjaro_music.app.library

import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.annotation.StringRes
import com.github.dezzk.monjaro_music.R
import com.github.dezzk.monjaro_music.core.Moirai
import com.github.dezzk.monjaro_music.data.State
import com.github.dezzk.monjaro_music.data.files.CoverArt
import com.github.dezzk.monjaro_music.data.files.TrackDetails
import com.github.dezzk.monjaro_music.databinding.CoverPanelBinding
import java.io.File

/** The playing track's cover at full height, with what the file is and where the cover came from. */
class CoverPanel(private val binding: CoverPanelBinding, onBack: () -> Unit) {

	private val context = binding.root.context
	private val coverSizePx = context.resources.getDimensionPixelSize(R.dimen.coverLargeSize)

	init {
		binding.coverLarge.clipToOutline = true
		binding.coverBack.setOnClickListener { onBack() }
	}

	/** Stacks the title under a cover that fits the card's width, and leaves out the file details. */
	fun useCompactLayout() {
		binding.root.orientation = LinearLayout.VERTICAL
		binding.coverLarge.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply {
			gravity = Gravity.CENTER_HORIZONTAL
		}
		binding.coverInfo.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
			topMargin = context.resources.getDimensionPixelSize(R.dimen.spaceLarge)
		}
		binding.coverInfo.setPadding(0, 0, 0, 0)
		binding.coverTitle.maxLines = 1
		binding.coverArtist.maxLines = 1
		binding.coverAlbum.visibility = View.GONE
		binding.coverFacts.visibility = View.GONE
	}

	fun show(@StringRes backLabel: Int) {
		val path = State.Track.path
		val file = File(path)
		binding.root.tag = path
		binding.coverBack.setText(backLabel)
		binding.coverTitle.text = State.Track.title
		binding.coverArtist.text = State.Track.artist
		binding.coverAlbum.text = State.Track.album
		binding.coverFile.text = file.name
		binding.coverFormat.text = file.extension.uppercase()
		binding.coverSource.text = ""
		binding.coverLarge.setImageResource(R.drawable.cover_placeholder)

		Moirai.BG.post {
			val cover = CoverArt.load(path, coverSizePx)
			val format = TrackDetails.formatLine(file, context)
			Moirai.MAIN.post {
				if (binding.root.tag != path) return@post
				cover.bitmap?.let { binding.coverLarge.setImageBitmap(it) }
				binding.coverFormat.text = format
				binding.coverSource.text = when (cover.source) {
					CoverArt.Source.EMBEDDED -> context.getString(R.string.coverSourceEmbedded)
					CoverArt.Source.FOLDER -> context.getString(R.string.coverSourceFolder, cover.folderImageName)
					CoverArt.Source.NONE -> context.getString(R.string.coverSourceNone)
				}
			}
		}
	}
}
