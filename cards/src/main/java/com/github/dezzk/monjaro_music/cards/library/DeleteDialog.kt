package com.github.dezzk.monjaro_music.cards.library

import android.view.LayoutInflater
import android.view.View
import com.github.dezzk.monjaro_music.cards.R
import com.github.dezzk.monjaro_music.cards.databinding.DeleteDialogBinding
import com.github.dezzk.monjaro_music.cards.databinding.DeleteNameBinding

/** Asks before files are deleted, naming them, over the whole window. */
class DeleteDialog(private val binding: DeleteDialogBinding) {

	class Item(val title: String, val duration: String)

	private val context = binding.root.context
	private var onConfirm: (() -> Unit)? = null

	val isShown: Boolean
		get() = binding.root.visibility == View.VISIBLE

	init {
		binding.root.setOnClickListener { hide() }
		binding.deleteCancel.setOnClickListener { hide() }
		binding.deleteConfirm.setOnClickListener {
			val action = onConfirm
			hide()
			action?.invoke()
		}
	}

	fun show(items: List<Item>, onConfirm: () -> Unit) {
		this.onConfirm = onConfirm
		val count = items.size
		val resources = context.resources

		binding.deleteTitle.text = if (count == 1) context.getString(R.string.deleteTitleOne)
		else resources.getQuantityString(R.plurals.deleteTitleMany, count, count)
		binding.deleteConfirm.text = if (count == 1) context.getString(R.string.actionDelete)
		else context.getString(R.string.deleteButtonMany, count)

		// Up to three names; past that two names and "and N more".
		val shown = if (count > MAX_NAMES) items.take(MAX_NAMES - 1) else items
		binding.deleteNames.removeAllViews()
		val inflater = LayoutInflater.from(context)
		for (item in shown) addName(inflater, item.title, item.duration)
		if (count > shown.size) {
			val rest = count - shown.size
			addName(inflater, resources.getQuantityString(R.plurals.deleteMore, rest, rest), "")
		}

		binding.root.visibility = View.VISIBLE
	}

	fun hide() {
		onConfirm = null
		binding.root.visibility = View.GONE
	}

	private fun addName(inflater: LayoutInflater, title: String, duration: String) {
		val row = DeleteNameBinding.inflate(inflater, binding.deleteNames, true)
		row.deleteNameTitle.text = title
		row.deleteNameDuration.text = duration
		row.deleteNameDuration.visibility = if (duration.isEmpty()) View.GONE else View.VISIBLE
	}

	companion object {
		private const val MAX_NAMES = 3
	}
}
