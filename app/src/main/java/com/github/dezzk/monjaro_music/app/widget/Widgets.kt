package com.github.dezzk.monjaro_music.app.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentCallbacks
import android.content.ComponentName
import android.content.Context
import android.content.res.Configuration
import android.media.AudioManager
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log
import android.widget.RemoteViews
import androidx.annotation.MainThread
import com.github.dezzk.monjaro_music.R
import com.github.dezzk.monjaro_music.api.MultimediaApp
import com.github.dezzk.monjaro_music.api.Player
import com.github.dezzk.monjaro_music.api.PlayerState
import com.github.dezzk.monjaro_music.api.RadioState
import com.github.dezzk.monjaro_music.api.RadioTuner
import com.github.dezzk.monjaro_music.api.togglePlay
import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Idle
import com.github.dezzk.monjaro_music.cards.TrackPart
import com.github.dezzk.monjaro_music.cards.player.StreamVolume
import com.github.dezzk.monjaro_music.cards.radio.toggleFavoriteOrExplain
import com.github.dezzk.monjaro_music.files.CoverArt
import com.github.dezzk.monjaro_music.files.Moirai
import java.util.concurrent.ConcurrentHashMap

/**
 * The widgets placed in the launchers: draws them again whenever the player, the radio, the time of
 * day or their settings change, and does what is pressed on them. While there are none it does
 * nothing at all.
 *
 * Everything is called on the main thread; the drawing itself goes on a thread of its own.
 */
@MainThread
class Widgets(private val context: Context, private val store: WidgetStore, private val player: Player, private val radio: RadioTuner) {

	/** Null on a head unit without widgets. */
	private val manager: AppWidgetManager? = AppWidgetManager.getInstance(context)
	val available: Boolean get() = manager != null
	private val hasRadio = MultimediaApp.hasRadio(context)
	private val volume = StreamVolume(context, AudioManager.STREAM_MUSIC)

	private var ids = emptyList<Int>()

	// When each of them was last heard, for the widgets that hide while nothing plays.
	private var musicHeardAt = NEVER
	private var radioHeardAt = NEVER

	private val onPlayer = Player.Listener { update() }
	private val onRadio = RadioTuner.Listener { update() }
	private val onConfiguration = object : ComponentCallbacks {
		override fun onConfigurationChanged(newConfig: Configuration) = update()
		override fun onLowMemory() = Unit
	}

	private val worker by lazy { Worker() }

	// The system's word

	/** Looks which widgets there are, and what changed about them. */
	fun refresh() {
		val before = ids
		ids = manager?.let { manager -> WidgetProvider.ALL.flatMap { manager.getAppWidgetIds(ComponentName(context, it)).toList() } }.orEmpty()
		when {
			ids.isEmpty() == before.isEmpty() -> update()
			ids.isEmpty() -> stopListening()
			else -> startListening()
		}
	}

	/** Draws the widgets with these [ids] from scratch: the system has nothing to show for them. */
	fun redraw(ids: IntArray) {
		worker.forget(ids.toList())
		refresh()
		// The head unit's radio may not have been up yet when the widget first asked for it.
		if (radio.state.connection == RadioState.Connection.UNAVAILABLE && anyShowsRadio()) radio.connect()
	}

	fun onDeleted(ids: IntArray) {
		ids.forEach(store::delete)
		worker.forget(ids.toList())
		refresh()
	}

	fun onRestored(before: IntArray, after: IntArray) {
		store.move(before.zip(after).toMap())
		redraw(after)
	}

	private fun startListening() {
		context.registerComponentCallbacks(onConfiguration)
		player.addListener(onPlayer)
		if (hasRadio) radio.addListener(onRadio)
	}

	private fun stopListening() {
		context.unregisterComponentCallbacks(onConfiguration)
		player.removeListener(onPlayer)
		radio.removeListener(onRadio)
		Moirai.MAIN.removeCallbacks(updateLater)
	}

	// The settings

	class Placed(val id: Int, val size: WidgetSize, val settings: WidgetSettings)

	fun placed(): List<Placed> = ids.map { Placed(it, size(it), settings(it)) }

	fun settings(id: Int): WidgetSettings = store.settings(id)

	fun save(id: Int, settings: WidgetSettings) {
		store.save(id, settings)
		refresh()
	}

	/** What a tap showed, else what the launcher says, else what the widget asked for when it was placed. */
	fun size(id: Int): WidgetSize {
		val reported = reportedSize(id)
		return store.measured(id, reported) ?: reported ?: startSize(id)
	}

	private fun reportedSize(id: Int): WidgetSize? {
		val options = manager?.getAppWidgetOptions(id) ?: return null
		val landscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
		val width = options.getInt(if (landscape) AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH else AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
		val height = options.getInt(if (landscape) AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
		return if (width > 0 && height > 0) WidgetSize(width, height) else null
	}

	private fun startSize(id: Int): WidgetSize {
		val provider = manager?.getAppWidgetInfo(id) ?: return FALLBACK_SIZE
		return WidgetSize(dp(provider.minWidth), dp(provider.minHeight))
	}

	private fun dp(pixels: Int): Int = Math.round(pixels / context.resources.displayMetrics.density)

	// Presses

	fun run(id: Int, command: WidgetCommand) {
		when (command) {
			is WidgetCommand.Press -> press(command.button, showsRadio(settings(id)))
			is WidgetCommand.Seek -> seek(command.step)
			is WidgetCommand.PlayTrack -> if (command.path != player.state.track.path) player.playFromQueue(command.path)
			is WidgetCommand.PlayChapter -> playFrom(command.start)
			is WidgetCommand.PlayStation -> radio.state.favorites.firstOrNull { it.frequency == command.frequency }?.let(radio::tune)
			is WidgetCommand.Open -> Unit // the launcher has opened the window itself
		}
	}

	private fun press(button: WidgetButton, onRadio: Boolean) {
		when (button) {
			WidgetButton.PLAY -> if (onRadio) playRadio() else player.togglePlay()
			WidgetButton.PREVIOUS -> if (onRadio) radio.seek(up = false) else player.previous()
			WidgetButton.NEXT -> if (onRadio) radio.seek(up = true) else player.next()
			WidgetButton.SHUFFLE -> player.toggleShuffle()
			WidgetButton.REPEAT -> player.cycleRepeat()
			WidgetButton.BACK -> player.skipBack()
			WidgetButton.FORWARD -> player.skipForward()
			WidgetButton.QUIETER -> volume.step(louder = false)
			WidgetButton.LOUDER -> volume.step(louder = true)
			WidgetButton.FAVORITE -> radio.state.tuned?.let { radio.toggleFavoriteOrExplain(it, context) }
			WidgetButton.SOURCE -> if (onRadio) player.returnFromRadio() else player.openRadio()
		}
	}

	private fun playRadio() {
		if (radio.state.playing) return radio.pause()
		radio.connect() // does nothing while the radio is there
		radio.play()
	}

	private fun seek(step: Int) {
		val part = TrackPart.of(player.state)
		// The middle of the step, but the first one is there to start over.
		val share = if (step == 0) 0F else (step + 0.5F) / WidgetCommand.SEEK_STEPS
		player.seekTo(part.start + (part.length * share).toLong())
	}

	private fun playFrom(position: Long) {
		player.seekTo(position)
		if (!player.state.playing) player.play()
	}

	/** A tap opened the window from the widget [id], [width] by [height] pixels large: some launchers do not say its size. */
	fun onOpenedFrom(id: Int, width: Int, height: Int) {
		val measured = WidgetSize(dp(width), dp(height))
		if (id !in ids || measured.width == 0 || measured.height == 0 || measured == size(id)) return
		store.saveMeasured(id, reportedSize(id), measured)
		update()
	}

	// Drawing

	fun rows(id: Int): WidgetRows? = worker.rows[id]

	private fun showsRadio(settings: WidgetSettings) = hasRadio && WidgetContent.showsRadio(player.state, settings.source)

	private fun anyShowsRadio() = ids.any { showsRadio(settings(it)) }

	private val updateLater = Runnable { update() }

	private fun update() {
		if (ids.isEmpty()) return
		val now = SystemClock.elapsedRealtime()
		if (player.state.playing) musicHeardAt = now
		if (radio.state.playing) radioHeardAt = now

		val requests = ids.map { id ->
			val settings = settings(id)
			Request(id, size(id), settings, hidden = settings.idle == Idle.HIDE && silent(settings, now))
		}
		if (radio.state.connection == RadioState.Connection.IDLE && anyShowsRadio()) radio.connect()

		// Nobody else would tell when a pause has become long enough to hide a widget.
		Moirai.MAIN.removeCallbacks(updateLater)
		if (requests.any { it.settings.idle == Idle.HIDE && !it.hidden }) Moirai.MAIN.postDelayed(updateLater, HIDE_AFTER_MILLIS)

		worker.draw(Snapshot(requests, player.state, radio.state, context.resources.configuration.isNight))
	}

	/** What the widget follows has been silent for a while. */
	private fun silent(settings: WidgetSettings, now: Long): Boolean {
		val heardAt = if (showsRadio(settings)) radioHeardAt else musicHeardAt
		return heardAt == NEVER || now - heardAt >= HIDE_AFTER_MILLIS
	}

	/** One widget to draw. */
	private data class Request(val id: Int, val size: WidgetSize, val settings: WidgetSettings, val hidden: Boolean)

	private class Snapshot(val requests: List<Request>, val player: PlayerState, val radio: RadioState, val night: Boolean)

	/** Draws the latest [Snapshot], leaving out the ones that came and went while it was busy. */
	private inner class Worker {
		private val handler = Handler(HandlerThread("widgets").apply { start() }.looper)
		private val renderer = WidgetRenderer(context) { path, side -> CoverArt.load(path, side).bitmap }

		/** Read by the launcher's threads too. */
		val rows = ConcurrentHashMap<Int, WidgetRows>()

		@Volatile
		private var latest: Snapshot? = null
		private val drawLatest = Runnable { latest?.let(::drawAll) }

		// Only touched on the worker's thread.
		private val shown = HashMap<Int, Shown>()
		private val intents = HashMap<Int, WidgetIntents>()

		fun draw(snapshot: Snapshot) {
			latest = snapshot
			handler.removeCallbacks(drawLatest)
			handler.post(drawLatest)
		}

		fun forget(ids: List<Int>) {
			handler.post {
				ids.forEach(shown::remove)
				rows.keys.removeAll(ids.toSet())
			}
		}

		private fun drawAll(snapshot: Snapshot) {
			for (request in snapshot.requests) {
				val before = shown[request.id]
				val after = if (request.hidden) hide(request, before) else show(request, snapshot, before)
				shown[request.id] = after
			}
		}

		private fun hide(request: Request, before: Shown?): Shown {
			if (before !is Shown.Nothing) send(request.id) { updateAppWidget(it, RemoteViews(context.packageName, R.layout.widget_hidden)) }
			return Shown.Nothing
		}

		private fun show(request: Request, snapshot: Snapshot, before: Shown?): Shown {
			val basis = Basis(request, snapshot)
			val face = if (before is Shown.Face && before.basis == basis) before.drawn.face
			else WidgetFace(request.size, request.settings, WidgetContent.of(snapshot.player, snapshot.radio, hasRadio, request.settings.source, context), snapshot.night)

			if (before is Shown.Face && before.drawn.face == face) {
				val progress = renderer.progressOf(before.drawn.layout, snapshot.player)
				if (progress != before.progress) send(request.id) { partiallyUpdateAppWidget(it, renderer.progressViews(before.drawn, progress)) }
				return Shown.Face(basis, before.drawn, progress)
			}

			val drawn = renderer.draw(face, snapshot.player, intents.getOrPut(request.id) { WidgetIntents(context, request.id) })
			val rowsBefore = rows[request.id]
			if (drawn.rows != null) rows[request.id] = drawn.rows else rows.remove(request.id)
			send(request.id) { updateAppWidget(it, drawn.views) }
			if (drawn.rows != null && drawn.rows != rowsBefore) send(request.id) { notifyAppWidgetViewDataChanged(it, R.id.widgetList) }
			return Shown.Face(basis, drawn, renderer.progressOf(drawn.layout, snapshot.player))
		}

		private fun send(id: Int, command: AppWidgetManager.(Int) -> Unit) {
			try {
				manager?.command(id)
			} catch (e: RuntimeException) {
				// A widget the system would not take is no reason to stop the music.
				Log.e(TAG, "Cannot update the widget $id", e)
			}
		}
	}

	/** What a widget shows now. */
	private sealed interface Shown {
		object Nothing : Shown
		class Face(val basis: Basis, val drawn: WidgetRenderer.Drawn, val progress: WidgetProgress) : Shown
	}

	/** What a widget was drawn from, without what changes every second: while it stays the same, only the progress moves. */
	private data class Basis(val request: Request, val player: PlayerState, val chapter: Int?, val radio: RadioState, val night: Boolean) {
		constructor(request: Request, snapshot: Snapshot) : this(
			request, snapshot.player.copy(position = 0L, sleepTimer = null), TrackPart.of(snapshot.player).chapter, snapshot.radio, snapshot.night,
		)
	}

	private companion object {
		const val TAG = "Widgets"
		const val NEVER = -1L
		/** A short pause, as for a phone call or between two tracks, does not hide a widget. */
		const val HIDE_AFTER_MILLIS = 30_000L
		val FALLBACK_SIZE = WidgetSize(620, 200)
	}
}
