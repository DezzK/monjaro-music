package com.github.dezzk.monjaro_music.cards.radio

import android.graphics.Typeface
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.annotation.ColorRes
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.github.dezzk.monjaro_music.api.RadioStation
import com.github.dezzk.monjaro_music.cards.MEDIUM_TYPEFACE
import com.github.dezzk.monjaro_music.cards.R
import com.github.dezzk.monjaro_music.cards.databinding.StationRowBinding
import com.github.dezzk.monjaro_music.cards.runEqualizer

/** One line of the station list: a station, or the note under the favorites. */
sealed class StationItem {
	abstract val key: String

	data class Station(
		val station: RadioStation,
		val frequency: String,
		/** The RDS name; for AM, which has none, the unit. */
		val name: String,
		/** The genre, or a word that the station sends no RDS; empty for AM. */
		val details: String,
		/** The station has a name of its own to show. */
		val named: Boolean,
		val current: Boolean,
		/** The current station is on the air, so its mark bounces. */
		val playing: Boolean,
		val favorite: Boolean,
	) : StationItem() {
		override val key: String get() = station.frequency.toString()
	}

	data class Note(val text: String) : StationItem() {
		override val key: String get() = NOTE_KEY
	}

	private companion object {
		const val NOTE_KEY = "note"
	}
}

class StationAdapter(
	private val onClick: (RadioStation) -> Unit,
	private val onStar: (RadioStation) -> Unit,
) : ListAdapter<StationItem, RecyclerView.ViewHolder>(DIFF) {

	private class StationHolder(val binding: StationRowBinding) : RecyclerView.ViewHolder(binding.root)
	private class NoteHolder(val text: TextView) : RecyclerView.ViewHolder(text)

	override fun getItemViewType(position: Int): Int = when (getItem(position)) {
		is StationItem.Station -> TYPE_STATION
		is StationItem.Note -> TYPE_NOTE
	}

	override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
		val inflater = LayoutInflater.from(parent.context)
		return if (viewType == TYPE_NOTE) NoteHolder(inflater.inflate(R.layout.station_note, parent, false) as TextView)
		else StationHolder(StationRowBinding.inflate(inflater, parent, false))
	}

	override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
		when (val item = getItem(position)) {
			is StationItem.Note -> (holder as NoteHolder).text.text = item.text
			is StationItem.Station -> bind((holder as StationHolder).binding, item)
		}
	}

	private fun bind(b: StationRowBinding, item: StationItem.Station) {
		val context = b.root.context
		fun color(@ColorRes id: Int) = ContextCompat.getColor(context, id)

		b.root.isActivated = item.current
		b.root.setOnClickListener { onClick(item.station) }

		b.playing.visibility = if (item.current) View.VISIBLE else View.INVISIBLE
		b.playing.runEqualizer(item.current && item.playing)

		b.frequency.text = item.frequency
		b.frequency.setTextColor(color(if (item.current) R.color.primary else R.color.textPrimary))

		b.name.text = item.name
		b.name.setTextColor(color(when {
			item.current -> R.color.primary
			item.named -> R.color.textPrimary
			else -> R.color.textSecondary
		}))
		b.name.typeface = if (item.current) MEDIUM_TYPEFACE else Typeface.DEFAULT
		b.name.setTextSize(TypedValue.COMPLEX_UNIT_PX, context.resources.getDimension(if (item.details.isEmpty()) R.dimen.textBody else R.dimen.textRowTitle))
		b.details.text = item.details
		b.details.visibility = if (item.details.isEmpty()) View.GONE else View.VISIBLE

		b.star.setImageResource(if (item.favorite) R.drawable.ic_star else R.drawable.ic_star_outline)
		b.star.imageTintList = ContextCompat.getColorStateList(context, if (item.favorite) R.color.primary else R.color.textSecondary)
		b.star.contentDescription = context.getString(if (item.favorite) R.string.cdRemoveFavorite else R.string.cdAddFavorite)
		b.star.setOnClickListener { onStar(item.station) }
	}

	override fun onViewRecycled(holder: RecyclerView.ViewHolder) {
		(holder as? StationHolder)?.binding?.playing?.runEqualizer(false)
	}

	private companion object {
		const val TYPE_STATION = 0
		const val TYPE_NOTE = 1

		val DIFF = object : DiffUtil.ItemCallback<StationItem>() {
			override fun areItemsTheSame(oldItem: StationItem, newItem: StationItem) = oldItem.key == newItem.key
			override fun areContentsTheSame(oldItem: StationItem, newItem: StationItem) = oldItem == newItem
		}
	}
}
