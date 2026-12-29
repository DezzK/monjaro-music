package com.github.dezzk.monjaro_music.app.widget

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.github.dezzk.monjaro_music.app.MusicApp
import com.github.dezzk.monjaro_music.app.main.MainActivity
import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Tap

/**
 * What a press on a widget asks for. It travels through the launcher as an address, such as
 * "widget://7/press/PLAY": the system tells pending intents apart by it.
 */
sealed interface WidgetCommand {

	data class Press(val button: WidgetButton) : WidgetCommand
	/** Moves to this step of the progress bar, one of [SEEK_STEPS]. */
	data class Seek(val step: Int) : WidgetCommand
	data class PlayTrack(val path: String) : WidgetCommand
	/** The chapter that starts here. */
	data class PlayChapter(val start: Long) : WidgetCommand
	data class PlayStation(val frequency: Int) : WidgetCommand
	/** Opens the app's window, [byButton] or by a tap anywhere else on the widget. */
	data class Open(val screen: Tap, val byButton: Boolean = false) : WidgetCommand

	fun address(id: Int): Uri {
		val (kind, argument) = when (this) {
			is Press -> PRESS to button.name
			is Seek -> SEEK to step.toString()
			is PlayTrack -> TRACK to path
			is PlayChapter -> CHAPTER to start.toString()
			is PlayStation -> STATION to frequency.toString()
			is Open -> (if (byButton) OPEN_BY_BUTTON else OPEN) to screen.name
		}
		return Uri.Builder().scheme(SCHEME).authority(id.toString()).appendPath(kind).appendPath(argument).build()
	}

	companion object {
		/** How many places of the progress bar a tap can hit: a launcher tells only which view was tapped, not where. */
		const val SEEK_STEPS = 20

		private const val SCHEME = "widget"
		private const val PRESS = "press"
		private const val SEEK = "seek"
		private const val TRACK = "track"
		private const val CHAPTER = "chapter"
		private const val STATION = "station"
		private const val OPEN = "open"
		private const val OPEN_BY_BUTTON = "openByButton"

		/** The widget and what was pressed on it; null for an intent that did not come from one. */
		fun of(intent: Intent): Pair<Int, WidgetCommand>? {
			val address = intent.data?.takeIf { it.scheme == SCHEME } ?: return null
			val id = address.authority?.toIntOrNull() ?: return null
			val (kind, argument) = address.pathSegments.takeIf { it.size == 2 } ?: return null
			val command = when (kind) {
				PRESS -> named<WidgetButton>(argument)?.let(::Press)
				SEEK -> argument.toIntOrNull()?.let(::Seek)
				TRACK -> PlayTrack(argument)
				CHAPTER -> argument.toLongOrNull()?.let(::PlayChapter)
				STATION -> argument.toIntOrNull()?.let(::PlayStation)
				OPEN, OPEN_BY_BUTTON -> named<Tap>(argument)?.let { Open(it, byButton = kind == OPEN_BY_BUTTON) }
				else -> null
			} ?: return null
			return id to command
		}
	}
}

/** The pending intents one widget hands to its launcher. */
class WidgetIntents(private val context: Context, val id: Int) {

	private val made = HashMap<WidgetCommand, PendingIntent>()

	fun of(command: WidgetCommand): PendingIntent = made.getOrPut(command) {
		if (command is WidgetCommand.Open) openWindow(command)
		else PendingIntent.getBroadcast(context, 0, toReceiver().setData(command.address(id)), PendingIntent.FLAG_UPDATE_CURRENT or MUTABLE)
	}

	/** Starts the window itself rather than through the receiver, so it opens on the screen the widget is on. */
	private fun openWindow(command: WidgetCommand.Open): PendingIntent {
		val intent = Intent(context, MainActivity::class.java).setData(command.address(id)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
		return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or MUTABLE)
	}

	/** One for every row of the list: each row adds its own address, see [forRow]. */
	val rowTemplate: PendingIntent by lazy {
		PendingIntent.getBroadcast(context, 0, toReceiver(), PendingIntent.FLAG_UPDATE_CURRENT or MUTABLE)
	}

	private fun toReceiver() = Intent(context, WidgetCommandReceiver::class.java).addFlags(Intent.FLAG_RECEIVER_FOREGROUND)

	companion object {
		fun forRow(id: Int, command: WidgetCommand): Intent = Intent().setData(command.address(id))

		/** The launcher adds where on the screen the tapped view is, and a row its address. */
		private val MUTABLE = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
	}
}

/** Gets the presses on every widget, also when they have to start the app. */
class WidgetCommandReceiver : BroadcastReceiver() {
	override fun onReceive(context: Context, intent: Intent) {
		val (id, command) = WidgetCommand.of(intent) ?: return
		MusicApp.of(context).widgets.run(id, command)
	}
}
