package com.github.dezzk.monjaro_music.app.library

import android.graphics.Typeface
import android.graphics.drawable.AnimatedVectorDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.annotation.ColorRes
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.github.dezzk.monjaro_music.R
import com.github.dezzk.monjaro_music.app.library.LibraryRow.Leading
import com.github.dezzk.monjaro_music.app.library.LibraryRow.Trailing
import com.github.dezzk.monjaro_music.databinding.ListRowBinding

class LibraryAdapter(
	private val onClick: (LibraryRow) -> Unit,
	private val onLongClick: (LibraryRow) -> Unit,
	private val onRemove: (LibraryRow) -> Unit,
) : ListAdapter<LibraryRow, LibraryAdapter.RowHolder>(DIFF) {

	class RowHolder(val binding: ListRowBinding) : RecyclerView.ViewHolder(binding.root)

	/** While true the playing row's equalizer bounces; on pause it stands still. */
	var playbackRunning = false
		set(value) {
			if (field == value) return
			field = value
			currentList.forEachIndexed { i, row -> if (row.leading == Leading.PLAYING) notifyItemChanged(i) }
		}

	override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RowHolder =
		RowHolder(ListRowBinding.inflate(LayoutInflater.from(parent.context), parent, false))

	override fun onBindViewHolder(holder: RowHolder, position: Int) {
		val row = getItem(position)
		val b = holder.binding
		val context = b.root.context
		fun color(@ColorRes id: Int) = ContextCompat.getColor(context, id)

		b.root.isActivated = row.highlighted
		b.root.setOnClickListener { onClick(row) }
		b.root.setOnLongClickListener {
			onLongClick(row)
			true
		}

		// Leading: an icon, or the chapter number.
		b.leadingNumber.visibility = if (row.leading == Leading.NUMBER) View.VISIBLE else View.GONE
		b.leadingIcon.visibility = if (row.leading == Leading.NUMBER) View.GONE else View.VISIBLE
		b.leadingNumber.text = row.number
		b.leadingNumber.setTextColor(color(if (row.accent) R.color.primary else R.color.textSecondary))

		val icon = ICONS.getValue(row.leading)
		if (row.leading != Leading.NUMBER) {
			val size = context.resources.getDimensionPixelSize(icon.size)
			b.leadingIcon.layoutParams = b.leadingIcon.layoutParams.apply { width = size; height = size }
			// Swap the picture only when it changes, so rebinding the row leaves a bouncing equalizer bouncing.
			if (b.leadingIcon.tag != icon.drawable) {
				b.leadingIcon.tag = icon.drawable
				b.leadingIcon.setImageDrawable(ContextCompat.getDrawable(context, icon.drawable)?.mutate())
			}
			b.leadingIcon.imageTintList = icon.tint?.let { ContextCompat.getColorStateList(context, it) }
		}
		animateEqualizer(b.leadingIcon, row.leading == Leading.PLAYING && playbackRunning)

		b.rowTitle.text = row.title
		b.rowTitle.setTextColor(color(when {
			row.accent -> R.color.primary
			row.muted -> R.color.textSecondary
			else -> R.color.textPrimary
		}))
		b.rowTitle.typeface = if (row.accent) MEDIUM else Typeface.DEFAULT

		b.rowSubtitle.text = row.subtitle
		b.rowSubtitle.visibility = if (row.subtitle.isEmpty()) View.GONE else View.VISIBLE

		b.playingHere.visibility = if (row.playingHere) View.VISIBLE else View.GONE
		b.rowTrailing.text = row.trailingText
		b.rowTrailing.visibility = if (row.trailingText.isEmpty()) View.GONE else View.VISIBLE
		b.rowTrailing.setTextColor(color(if (row.accent) R.color.primary else R.color.textSecondary))

		b.rowChevron.visibility = if (row.trailing == Trailing.CHEVRON) View.VISIBLE else View.GONE
		b.rowRemove.visibility = if (row.trailing == Trailing.REMOVE) View.VISIBLE else View.GONE
		b.rowRemove.setOnClickListener { onRemove(row) }
	}

	override fun onViewRecycled(holder: RowHolder) {
		animateEqualizer(holder.binding.leadingIcon, false)
	}

	private fun animateEqualizer(view: ImageView, run: Boolean) {
		val equalizer = view.drawable as? AnimatedVectorDrawable ?: return
		if (run == equalizer.isRunning) return
		if (run) equalizer.start()
		else {
			equalizer.stop()
			equalizer.reset() // back to the still picture
		}
	}

	private class Icon(val drawable: Int, val size: Int, val tint: Int?)

	companion object {
		private val MEDIUM: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)

		private val ICONS = mapOf(
			Leading.FOLDER to Icon(R.drawable.ic_folder, R.dimen.rowIconFolder, R.color.textSecondary),
			Leading.NOTE to Icon(R.drawable.ic_note, R.dimen.rowIconNote, R.color.textSecondary),
			Leading.PLAYING to Icon(R.drawable.ic_equalizer, R.dimen.rowIconPlaying, R.color.primary),
			Leading.NUMBER to Icon(R.drawable.ic_note, R.dimen.rowIconNote, null),
			// The check boxes carry their own two colors.
			Leading.CHECK_ON to Icon(R.drawable.ic_check_on, R.dimen.rowIconCheck, null),
			Leading.CHECK_OFF to Icon(R.drawable.ic_check_off, R.dimen.rowIconCheck, null),
		)

		private val DIFF = object : DiffUtil.ItemCallback<LibraryRow>() {
			override fun areItemsTheSame(oldItem: LibraryRow, newItem: LibraryRow) = oldItem.key == newItem.key
			override fun areContentsTheSame(oldItem: LibraryRow, newItem: LibraryRow) = oldItem == newItem
		}
	}
}
