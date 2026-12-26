package com.github.dezzk.monjaro_music.app.player

import android.content.SharedPreferences
import com.github.dezzk.monjaro_music.api.PlayerSettings
import com.github.dezzk.monjaro_music.cards.ScreenMemory
import com.github.dezzk.monjaro_music.files.ExplorerFile
import java.io.File

/** What the app keeps between launches. The queue and the media keys keep their own part in [preferences]. */
class SavedState(val preferences: SharedPreferences) : ScreenMemory {

	override var directory: File
		get() {
			val savedPath = preferences.getString(Key.DIRECTORY, null) ?: ExplorerFile.ROOT
			val savedFile = File(savedPath)
			return if (savedFile.exists()) savedFile else File(ExplorerFile.ROOT) // the saved folder may be gone, or its drive unplugged
		}
		set(value) = preferences.put(Key.DIRECTORY, value.absolutePath)

	override var radioShown: Boolean
		get() = preferences.getBoolean(Key.RADIO_SHOWN, false)
		set(value) = preferences.put(Key.RADIO_SHOWN, value)

	/** The music was on when the app stopped, or is on now: the next launch goes on with it. */
	var playing: Boolean
		get() = preferences.getBoolean(Key.IS_PLAYING, false)
		set(value) = preferences.put(Key.IS_PLAYING, value)

	var trackPath: String
		get() = preferences.getString(Key.PATH, null).orEmpty()
		set(value) = preferences.put(Key.PATH, value)

	var trackPosition: Int
		get() = preferences.getInt(Key.SEEK, 0)
		set(value) = preferences.put(Key.SEEK, value)

	var skipSeconds: Int
		get() = preferences.getInt(Key.SEEK_JUMP, PlayerSettings.SKIP_SECONDS_DEFAULT)
		set(value) = preferences.put(Key.SEEK_JUMP, value)

	var speed: Float
		get() = preferences.getFloat(Key.PLAYBACK_SPEED, PlayerSettings.SPEED_DEFAULT)
		set(value) = preferences.put(Key.PLAYBACK_SPEED, value)

	internal object Key {
		const val DIRECTORY = "CurrentDirectory"
		const val PLAYLIST = "Playlist"
		const val PATH = "CurrentTrack"
		const val IS_PLAYING = "IsPlaying"
		const val SEEK = "Seek"
		const val SEEK_JUMP = "SeekJump"
		const val PLAYBACK_SPEED = "PlaybackSpeed"
		const val RADIO_SHOWN = "RadioShown"
		const val MEDIA_KEYS_OURS = "MediaKeysOurs"

		const val REPEAT = "Repeat"
		const val SHUFFLE = "Shuffle"
	}
}
