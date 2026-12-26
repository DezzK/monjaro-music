package com.github.dezzk.monjaro_music.cards.library

/** The tracks picked by a long press in the current folder. Empty means selection is off. */
class TrackSelection {

	private val paths = LinkedHashSet<String>()

	val isActive: Boolean
		get() = paths.isNotEmpty()

	val size: Int
		get() = paths.size

	fun contains(path: String) = paths.contains(path)

	fun toggle(path: String) {
		if (!paths.remove(path)) paths.add(path)
	}

	/** Selects all of [candidates], or clears the selection when they are all selected already. */
	fun toggleAll(candidates: List<String>) {
		if (candidates.isNotEmpty() && paths.containsAll(candidates)) paths.clear()
		else paths.addAll(candidates)
	}

	fun clear() = paths.clear()

	/** The selected tracks in the order of [order], the folder's order. */
	fun inOrderOf(order: List<String>): List<String> = order.filter { paths.contains(it) }
}
