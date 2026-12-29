package com.github.dezzk.monjaro_music.cards.library

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.SimpleItemAnimator
import com.github.dezzk.monjaro_music.api.Player
import com.github.dezzk.monjaro_music.api.PlayerState
import com.github.dezzk.monjaro_music.api.endOf
import com.github.dezzk.monjaro_music.api.indexAt
import com.github.dezzk.monjaro_music.cards.OnTextChangeListener
import com.github.dezzk.monjaro_music.cards.R
import com.github.dezzk.monjaro_music.cards.ScreenMemory
import com.github.dezzk.monjaro_music.cards.TrackLabels
import com.github.dezzk.monjaro_music.cards.databinding.LibraryCardBinding
import com.github.dezzk.monjaro_music.cards.formatDuration
import com.github.dezzk.monjaro_music.cards.library.LibraryRow.Leading
import com.github.dezzk.monjaro_music.cards.library.LibraryRow.Trailing
import com.github.dezzk.monjaro_music.cards.showCurrentRow
import com.github.dezzk.monjaro_music.files.DriveWatcher
import com.github.dezzk.monjaro_music.files.FileCache
import java.io.File

/**
 * The library card: folders and tracks, and in its place the queue, the chapters, the settings with
 * the About panel and the app's own page under them, or the cover. Owns selection and search, which only apply to a folder.
 * Beside the search, a button switches the window to the radio.
 */
class LibraryController(
	private val binding: LibraryCardBinding,
	private val deleteDialog: DeleteDialog,
	/** Too narrow for labeled action buttons and side-by-side settings. */
	private val compact: Boolean,
	private val player: Player,
	private val memory: ScreenMemory,
	/** Null when the app around has nothing to add to the settings. */
	private val appPage: SettingsPage?,
	private val host: Host,
) : Player.Listener {

	interface Host {
		/** What the card shows now, so the player can mark the control that opened it. */
		fun onModeChanged(mode: LibraryMode)

		/** Closing a panel now leads to the player rather than to the folder. */
		fun panelsCloseToPlayer(): Boolean

		fun showPlayer()

		/** The head unit has a radio to switch to. */
		val radioAvailable: Boolean

		fun openRadio()
	}

	private val context: Context = binding.root.context
	private val folder = FolderListing()
	private val drives = DriveWatcher(context) { refreshDrives() }
	private val selection = TrackSelection()
	private val info = TrackInfoCache {
		renderHeader()
		renderList()
	}
	private val settings = SettingsPanel(binding.settingsPanel, player)
	private val about = AboutPanel(binding.aboutPanel)
	private val cover = CoverPanel(binding.coverPanel) { closeCover() }
	private val adapter = LibraryAdapter(::onRowClick, ::onRowLongClick, ::onRowRemove)

	var mode = LibraryMode.FOLDER
		private set
	private var shown = player.state
	private var coverReturnMode = LibraryMode.FOLDER
	private var searchQuery: String? = null
	private var shownChapter = NO_CHAPTER
	private var scrollToCurrent = false

	fun initialize() {
		adapter.playbackRunning = shown.playing
		binding.list.adapter = adapter
		(binding.list.itemAnimator as? SimpleItemAnimator)?.supportsChangeAnimations = false

		binding.back.setOnClickListener { onBack() }
		binding.search.setOnClickListener { openSearch() }
		binding.settings.setOnClickListener { setMode(LibraryMode.SETTINGS) }
		binding.openRadio.setOnClickListener { host.openRadio() }
		binding.openAbout.setOnClickListener { setMode(LibraryMode.ABOUT) }
		if (appPage != null) {
			binding.openAppPage.setText(appPage.title)
			binding.openAppPage.setCompoundDrawablesRelativeWithIntrinsicBounds(appPage.icon, 0, 0, 0)
			binding.openAppPage.setOnClickListener { setMode(LibraryMode.APP_PAGE) }
			binding.appPage.addView(appPage.createView(binding.appPage))
		}
		binding.clearQueue.setOnClickListener { player.clearQueue() }

		binding.cancelSelection.setOnClickListener {
			selection.clear()
			render()
		}
		binding.selectAll.setOnClickListener {
			selection.toggleAll(visibleTracks())
			render()
		}
		binding.playSelected.setOnClickListener { playSelected() }
		binding.queueSelected.setOnClickListener { queueSelected() }
		binding.deleteSelected.setOnClickListener { confirmDelete() }

		binding.closeSearch.setOnClickListener { closeSearch() }
		binding.searchField.addTextChangedListener(object : OnTextChangeListener {
			override fun afterTextChanged(s: android.text.Editable?) {
				if (searchQuery == null) return
				searchQuery = s?.toString().orEmpty()
				renderList()
			}
		})
		binding.searchField.setOnEditorActionListener { _, actionId, _ ->
			if (actionId == EditorInfo.IME_ACTION_SEARCH) hideKeyboard()
			actionId == EditorInfo.IME_ACTION_SEARCH
		}

		if (compact) {
			listOf(binding.playSelected, binding.queueSelected, binding.deleteSelected, binding.clearQueue, binding.openAppPage, binding.openAbout, binding.openRadio).forEach { it.showIconOnly() }
			settings.useCompactLayout()
			about.useCompactLayout()
			cover.useCompactLayout()
		}
		settings.initialize()
		about.initialize()
		openFolder(memory.directory)
		render()
		drives.start()
		player.addListener(this)
	}

	fun release() {
		player.removeListener(this)
		drives.stop()
		settings.release()
		about.release()
		info.release()
	}

	// The now playing card opens these; pressing the same control again closes it.
	fun openQueue() = setMode(if (mode == LibraryMode.QUEUE) LibraryMode.FOLDER else LibraryMode.QUEUE)

	fun openChapters() {
		if (!shown.track.hasChapters) return
		setMode(if (mode == LibraryMode.CHAPTERS) LibraryMode.FOLDER else LibraryMode.CHAPTERS)
	}

	fun openCover() {
		if (!shown.track.isSet) return
		if (mode == LibraryMode.COVER) {
			closeCover()
			return
		}
		coverReturnMode = if (mode == LibraryMode.CHAPTERS) LibraryMode.CHAPTERS else LibraryMode.FOLDER
		setMode(LibraryMode.COVER)
	}

	/** Closes whatever panel is open and shows the folder. */
	fun showFolder() {
		if (mode != LibraryMode.FOLDER) setMode(LibraryMode.FOLDER)
	}

	/** Steps back one level; false when there is nowhere to go and the app should leave. */
	fun onBack(): Boolean {
		val parent = folder.parent()
		when {
			deleteDialog.isShown -> deleteDialog.hide()
			mode == LibraryMode.COVER -> closeCover()
			underSettings -> backToSettings()
			mode != LibraryMode.FOLDER -> closePanel()
			selection.isActive -> {
				selection.clear()
				render()
			}
			searchQuery != null -> closeSearch()
			parent != null -> openDirectory(parent)
			else -> return false
		}
		return true
	}

	private fun closeCover() = if (coverReturnMode == LibraryMode.FOLDER) closePanel() else setMode(coverReturnMode)

	/** The panel opened from the settings and leads back to them. */
	private val underSettings: Boolean get() = mode == LibraryMode.ABOUT || mode == LibraryMode.APP_PAGE

	private fun backToSettings() = setMode(LibraryMode.SETTINGS)

	private fun closePanel() {
		if (host.panelsCloseToPlayer()) host.showPlayer() else setMode(LibraryMode.FOLDER)
	}

	private fun showCover() = cover.show(shown.track, when {
		coverReturnMode == LibraryMode.CHAPTERS -> R.string.backToChapters
		host.panelsCloseToPlayer() -> R.string.backToPlayer
		else -> R.string.backToList
	})

	private fun setMode(newMode: LibraryMode) {
		mode = newMode
		shownChapter = NO_CHAPTER
		scrollToCurrent = newMode == LibraryMode.QUEUE || newMode == LibraryMode.CHAPTERS
		when (newMode) {
			LibraryMode.COVER -> showCover()
			LibraryMode.ABOUT -> about.show()
			LibraryMode.APP_PAGE -> appPage?.onShown()
			LibraryMode.QUEUE -> info.requestMetadata(shown.queue.tracks)
			else -> Unit
		}
		hideKeyboard()
		render()
		host.onModeChanged(newMode)
	}

	/**
	 * Lists the drives again. A remembered folder opens as soon as its drive is there: the head unit
	 * can mount it long after this screen opened. A folder whose drive is gone gives way to the
	 * internal storage, and stays remembered until the user opens another one.
	 */
	fun refreshDrives() {
		FileCache.clear()
		val remembered = memory.directory
		if (remembered.absolutePath == folder.directory.absolutePath) folder.reload() else openFolder(remembered)
		render()
	}

	/** The user goes to [dir], and it is remembered. */
	private fun openDirectory(dir: File) {
		memory.directory = dir
		openFolder(dir)
		hideKeyboard()
		if (mode != LibraryMode.FOLDER) setMode(LibraryMode.FOLDER) else render()
	}

	private fun openFolder(dir: File) {
		folder.open(dir)
		selection.clear()
		searchQuery = null
		binding.searchField.text = null
		scrollToCurrent = true
	}

	// Rendering

	private fun render() {
		renderHeader()
		renderNav()
		renderContent()
	}

	private fun renderHeader() {
		binding.header.visibility = if (mode == LibraryMode.COVER) View.GONE else View.VISIBLE
		val (title, count) = when (mode) {
			LibraryMode.FOLDER -> folder.title(context) to folderCount()
			LibraryMode.QUEUE -> context.getString(R.string.queueTitle) to TrackLabels.joined(listOf(
				TrackLabels.trackCount(shown.queue.tracks.size, context), totalDuration(shown.queue.tracks)))
			LibraryMode.CHAPTERS -> shown.track.title to TrackLabels.joined(listOf(
				context.resources.getQuantityString(R.plurals.chapterCount, shown.track.chapters.size, shown.track.chapters.size),
				formatDuration(shown.track.duration)))
			LibraryMode.SETTINGS -> context.getString(R.string.settingsTitle) to ""
			LibraryMode.ABOUT -> context.getString(R.string.aboutTitle) to about.versionLabel
			LibraryMode.APP_PAGE -> appPage?.let { context.getString(it.title) }.orEmpty() to ""
			LibraryMode.COVER -> "" to ""
		}
		binding.headerTitle.text = title
		binding.headerCount.text = count
	}

	private fun folderCount(): String {
		val tracks = folder.tracks()
		return TrackLabels.joined(listOf(TrackLabels.contents(folder.folders().size, tracks.size, context), totalDuration(tracks)))
	}

	/** The summed length once every track's is known; empty until then. */
	private fun totalDuration(tracks: List<String>): String {
		if (tracks.isEmpty()) return ""
		val durations = tracks.map { info.metadata(it)?.duration ?: return "" }
		return formatDuration(durations.sum())
	}

	private fun renderNav() {
		val inFolder = mode == LibraryMode.FOLDER
		binding.navArea.visibility = if (mode == LibraryMode.COVER) View.GONE else View.VISIBLE
		binding.selectionBar.visibility = if (inFolder && selection.isActive) View.VISIBLE else View.GONE
		binding.searchBar.visibility = if (inFolder && !selection.isActive && searchQuery != null) View.VISIBLE else View.GONE
		binding.navBar.visibility = if (binding.selectionBar.visibility == View.GONE && binding.searchBar.visibility == View.GONE) View.VISIBLE else View.GONE

		binding.back.visibility = if (!inFolder || folder.parent() != null) View.VISIBLE else View.GONE
		binding.clearQueue.visibility = if (mode == LibraryMode.QUEUE) View.VISIBLE else View.GONE
		binding.openAbout.visibility = if (mode == LibraryMode.SETTINGS) View.VISIBLE else View.GONE
		binding.openAppPage.visibility = if (mode == LibraryMode.SETTINGS && appPage != null) View.VISIBLE else View.GONE
		binding.openRadio.visibility = if (inFolder && host.radioAvailable) View.VISIBLE else View.GONE
		binding.search.visibility = if (inFolder) View.VISIBLE else View.GONE
		binding.settings.visibility = if (inFolder) View.VISIBLE else View.GONE
		binding.selectedCount.text = context.getString(R.string.selected, selection.size)

		renderCrumbs()
	}

	private class Crumb(val label: String, val active: Boolean, val onClick: () -> Unit)

	private fun renderCrumbs() {
		val crumbs: List<Crumb>
		val separated: Boolean
		when {
			underSettings -> {
				crumbs = listOf(Crumb(context.getString(R.string.settingsTitle), false) { backToSettings() })
				separated = false
			}
			// Outside the folder view one chip names the folder to return to.
			mode != LibraryMode.FOLDER -> {
				crumbs = listOf(Crumb(folder.title(context), false) { setMode(LibraryMode.FOLDER) })
				separated = false
			}
			// At a drive's root the chips switch between drives.
			folder.isAtVolumeRoot -> {
				crumbs = if (folder.volumes.size > 1) folder.volumes.map { drive ->
					Crumb(folder.label(drive.root, context), drive.root.absolutePath == folder.directory.absolutePath) { openDirectory(drive.root) }
				} else emptyList()
				separated = false
			}
			else -> {
				crumbs = folder.ancestors().map { dir -> Crumb(folder.label(dir, context), false) { openDirectory(dir) } }
				separated = true
			}
		}

		val container = binding.crumbs
		container.removeAllViews()
		val inflater = LayoutInflater.from(context)
		crumbs.forEachIndexed { i, crumb ->
			if (separated && i > 0) inflater.inflate(R.layout.crumb_separator, container, true)
			val chip = inflater.inflate(R.layout.crumb_chip, container, false) as TextView
			chip.text = crumb.label
			chip.isActivated = crumb.active
			chip.setOnClickListener { crumb.onClick() }
			container.addView(chip)
		}
		binding.crumbsScroll.post { binding.crumbsScroll.fullScroll(View.FOCUS_RIGHT) }
	}

	private fun renderContent() {
		val isList = mode == LibraryMode.FOLDER || mode == LibraryMode.QUEUE || mode == LibraryMode.CHAPTERS
		binding.list.visibility = if (isList) View.VISIBLE else View.GONE
		binding.settingsPanel.root.visibility = if (mode == LibraryMode.SETTINGS) View.VISIBLE else View.GONE
		binding.aboutPanel.root.visibility = if (mode == LibraryMode.ABOUT) View.VISIBLE else View.GONE
		binding.appPage.visibility = if (mode == LibraryMode.APP_PAGE) View.VISIBLE else View.GONE
		binding.coverPanel.root.visibility = if (mode == LibraryMode.COVER) View.VISIBLE else View.GONE
		renderList()
	}

	private fun renderList() {
		val rows = when (mode) {
			LibraryMode.FOLDER -> folderRows()
			LibraryMode.QUEUE -> queueRows()
			LibraryMode.CHAPTERS -> chapterRows()
			else -> emptyList()
		}
		binding.emptyText.visibility = if (mode == LibraryMode.FOLDER && rows.isEmpty()) View.VISIBLE else View.GONE
		binding.emptyText.setText(if (searchQuery.isNullOrEmpty()) R.string.emptyFolder else R.string.nothingFound)

		val scroll = scrollToCurrent
		scrollToCurrent = false
		adapter.submitList(rows) { if (scroll) binding.list.showCurrentRow(rows.indexOfFirst { it.accent }) }
	}

	private fun folderRows(): List<LibraryRow> {
		info.requestCounts(folder.folders())
		info.requestMetadata(folder.tracks())

		val query = searchQuery?.trim()?.lowercase().orEmpty()
		val playing = shown.track.path
		val selecting = selection.isActive

		return folder.entries.mapNotNull { file ->
			val path = file.absolutePath
			val row = if (file.isDirectory) {
				val counts = info.counts(file)
				LibraryRow(
					key = path,
					title = folder.label(file, context),
					subtitle = counts?.let { TrackLabels.contents(it.folders, it.tracks, context) }.orEmpty(),
					leading = Leading.FOLDER,
					trailing = Trailing.CHEVRON,
					playingHere = playing.startsWith("$path/"),
				)
			} else {
				val metadata = info.metadata(path)
				val isPlaying = path == playing
				val checked = selecting && selection.contains(path)
				LibraryRow(
					key = path,
					title = TrackLabels.title(path, metadata),
					subtitle = metadata?.artist.orEmpty(),
					trailingText = TrackLabels.duration(metadata),
					leading = when {
						selecting -> if (checked) Leading.CHECK_ON else Leading.CHECK_OFF
						isPlaying -> Leading.PLAYING
						else -> Leading.NOTE
					},
					highlighted = checked || (isPlaying && !selecting),
					accent = isPlaying,
				)
			}
			row.takeIf { query.isEmpty() || it.title.lowercase().contains(query) || it.subtitle.lowercase().contains(query) || file.name.lowercase().contains(query) }
		}
	}

	private fun queueRows(): List<LibraryRow> {
		// The playing track by path: when it was deleted from the queue nothing is marked, and the
		// queue's position sits on the track before where playback goes on.
		val items = shown.queue.tracks
		val current = items.indexOf(shown.track.path)
		val played = if (current >= 0) current else shown.queue.index + 1
		return items.mapIndexed { i, path ->
			val metadata = info.metadata(path)
			val file = File(path)
			val isCurrent = i == current
			LibraryRow(
				key = path,
				title = TrackLabels.title(path, metadata),
				subtitle = TrackLabels.joined(listOf(metadata?.artist.orEmpty(), file.parentFile?.name.orEmpty())),
				trailingText = TrackLabels.duration(metadata),
				leading = if (isCurrent) Leading.PLAYING else Leading.NOTE,
				trailing = if (isCurrent) Trailing.NONE else Trailing.REMOVE,
				highlighted = isCurrent,
				accent = isCurrent,
				muted = i < played,
			)
		}
	}

	private fun chapterRows(): List<LibraryRow> {
		val chapters = shown.track.chapters
		val seek = shown.position
		val current = chapters.indexAt(seek)
		shownChapter = current

		return chapters.mapIndexed { i, chapter ->
			val end = chapters.endOf(i, shown.track.duration)
			val start = formatDuration(chapter.startTime)
			val isCurrent = i == current
			LibraryRow(
				key = chapter.startTime.toString(),
				title = TrackLabels.chapterTitle(chapter, context),
				subtitle = if (isCurrent) context.getString(R.string.chapterStartRemaining, start, formatDuration(end - seek))
				else context.getString(R.string.chapterStart, start),
				trailingText = formatDuration(end - chapter.startTime),
				leading = if (isCurrent) Leading.PLAYING else Leading.NUMBER,
				number = (i + 1).toString(),
				highlighted = isCurrent,
				accent = isCurrent,
				muted = i < current,
			)
		}
	}

	private fun visibleTracks(): List<String> = adapter.currentList.map { it.key }.filter { !File(it).isDirectory }

	// Row actions

	private fun onRowClick(row: LibraryRow) {
		when (mode) {
			LibraryMode.FOLDER -> {
				val file = File(row.key)
				when {
					row.leading == Leading.FOLDER -> if (!selection.isActive) openDirectory(file)
					selection.isActive -> {
						selection.toggle(row.key)
						render()
					}
					else -> player.playFolderFrom(row.key)
				}
			}
			LibraryMode.QUEUE -> if (row.key != shown.track.path) player.playFromQueue(row.key)
			LibraryMode.CHAPTERS -> {
				player.seekTo(row.key.toLong())
				if (!shown.playing) player.play()
			}
			else -> Unit
		}
	}

	private fun onRowLongClick(row: LibraryRow) {
		if (mode != LibraryMode.FOLDER || row.leading == Leading.FOLDER) return
		selection.toggle(row.key)
		hideKeyboard()
		render()
	}

	private fun onRowRemove(row: LibraryRow) = player.removeFromQueue(listOf(row.key))

	private fun selectedTracks(): List<String> = selection.inOrderOf(folder.tracks())

	private fun playSelected() {
		player.playTracks(selectedTracks())
		selection.clear()
		render()
	}

	private fun queueSelected() {
		player.enqueue(selectedTracks())
		selection.clear()
		render()
	}

	private fun confirmDelete() {
		val tracks = selectedTracks()
		val items = tracks.map { path ->
			val metadata = info.metadata(path)
			DeleteDialog.Item(TrackLabels.title(path, metadata), TrackLabels.duration(metadata))
		}
		deleteDialog.show(items) { delete(tracks) }
	}

	private fun delete(tracks: List<String>) {
		val deleted = tracks.filter { File(it).delete() }
		val failed = tracks.size - deleted.size
		if (failed > 0) Toast.makeText(context, context.resources.getQuantityString(R.plurals.deleteFailed, failed, failed), Toast.LENGTH_LONG).show()

		player.removeFromQueue(deleted)
		selection.clear()
		info.forgetCounts()
		folder.reload()
		render()
	}

	// Search

	private fun openSearch() {
		searchQuery = ""
		render()
		binding.searchField.requestFocus()
		inputMethodManager().showSoftInput(binding.searchField, InputMethodManager.SHOW_IMPLICIT)
	}

	private fun closeSearch() {
		searchQuery = null
		binding.searchField.text = null
		hideKeyboard()
		render()
	}

	private fun hideKeyboard() {
		inputMethodManager().hideSoftInputFromWindow(binding.searchField.windowToken, 0)
		binding.searchField.clearFocus()
	}

	private fun inputMethodManager() = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager

	// The player

	override fun onPlayerChanged(state: PlayerState) {
		val before = shown
		shown = state
		adapter.playbackRunning = state.playing

		if (state.track != before.track) {
			when {
				mode == LibraryMode.CHAPTERS && !state.track.hasChapters -> setMode(LibraryMode.FOLDER)
				mode == LibraryMode.COVER -> showCover()
			}
			scrollToCurrent = mode == LibraryMode.FOLDER && state.track.path.startsWith(folder.directory.absolutePath + "/")
			renderHeader()
			renderList()
		} else if (mode == LibraryMode.CHAPTERS && state.position != before.position) {
			// The current chapter's row counts down the time left, so it redraws every tick.
			scrollToCurrent = state.track.chapters.indexAt(state.position) != shownChapter
			renderList()
		}

		if (mode == LibraryMode.QUEUE && state.queue !== before.queue) {
			info.requestMetadata(state.queue.tracks)
			renderHeader()
			renderList()
		}
	}

	companion object {
		private const val NO_CHAPTER = -1
	}
}
