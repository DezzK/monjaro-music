package com.github.dezzk.monjaro_music.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.github.dezzk.monjaro_music.core.ext.EMPTY
import com.github.dezzk.monjaro_music.core.ext.put
import com.github.dezzk.monjaro_music.data.files.Chapter
import com.github.dezzk.monjaro_music.data.files.ExplorerFile
import com.github.dezzk.monjaro_music.data.files.FileMetadata
import com.github.dezzk.monjaro_music.radio.MultimediaApp
import java.io.File

/**
 * Created by muhammad.mohsen on 11/3/2018.
 * holds application-wide state (such as current directory, shuffle/repeat states, etc.)
 * it's also responsible for persisting those variables (in shared preferences)
 * State should never be registered with the EventBus...the async nature of EventBus would prevent the State from being 'trustworthy'
 */

object State {

	private lateinit var sharedPreferences: SharedPreferences
	lateinit var applicationContext: Context

	fun initialize(context: Context) {
		if (initialized) return

		applicationContext = context
		sharedPreferences = context.getSharedPreferences(Const.MINIMALIST_SHARED_PREFERENCES, Context.MODE_PRIVATE)
		FileMetadata.initialize(context)
		queue = PlayQueue(sharedPreferences)
		queue.setTrack(Track.path) // the queue is saved without its position: find the saved track in it
		mediaKeys = MediaKeys(sharedPreferences) { MultimediaApp.releaseMediaKeys(applicationContext) }
		Track.update()
	}

	private val initialized: Boolean
		get() = ::sharedPreferences.isInitialized

	var currentDirectory: File
		get() {
			val savedPath = sharedPreferences.getString(Key.DIRECTORY, null) ?: ExplorerFile.ROOT
			val savedFile = File(savedPath)
			return if (savedFile.exists()) savedFile else File(ExplorerFile.ROOT) // the saved folder may be gone, or its drive unplugged
		}
		set(value) = sharedPreferences.put(Key.DIRECTORY, value.absolutePath)

	var isPlaying: Boolean
		get() = sharedPreferences.getBoolean(Key.IS_PLAYING, false)
		set(value) = sharedPreferences.put(Key.IS_PLAYING, value)

	/** Seconds skipped by a long press on "previous" or "next". */
	var seekJump: Int
		get() = sharedPreferences.getInt(Key.SEEK_JUMP, Settings.SEEK_JUMP_DEFAULT)
		set(value) = sharedPreferences.put(Key.SEEK_JUMP, value)

	var playbackSpeed: Float
		get() = sharedPreferences.getFloat(Key.PLAYBACK_SPEED, Settings.SPEED_DEFAULT)
		set(value) = sharedPreferences.put(Key.PLAYBACK_SPEED, value)

	/** The window shows the radio rather than the music; it opens that way again next time. */
	var radioShown: Boolean
		get() = sharedPreferences.getBoolean(Key.RADIO_SHOWN, false)
		set(value) = sharedPreferences.put(Key.RADIO_SHOWN, value)

	// current track state props
	// because getting the metadata is expensive, they're obtained once and stored here
	object Track {

		val exists
			get() = File(path).exists()

		/** There is a track to show, even if its file has gone since it started playing. */
		val isSet: Boolean
			get() = title.isNotEmpty()

		var path: String
			get() = sharedPreferences.getString(Key.PATH, String.EMPTY) ?: String.EMPTY
			set(value) = sharedPreferences.put(Key.PATH, value)

		var title = String.EMPTY
		var album = String.EMPTY
		var artist = String.EMPTY
		var duration = 0L

		var chapters: List<Chapter> = emptyList()
		val hasChapters: Boolean
			get() = chapters.size > 1

		var seek: Int
			get() = sharedPreferences.getInt(Key.SEEK, 0)
			set(value) = sharedPreferences.put(Key.SEEK, value)

		fun update(filePath: String = String.EMPTY) {
			path = filePath.ifBlank { path }

			val f = File(path)
			if (!ExplorerFile.isTrack(f)) {
				// Nothing of the previous track may linger: its chapters would steer "next".
				title = String.EMPTY
				album = String.EMPTY
				artist = String.EMPTY
				duration = 0L
				chapters = emptyList()
				return
			}

			try {
				val metadata = FileMetadata.getMetadata(f)
				title = metadata.title
				album = metadata.album
				artist = metadata.artist
				duration = metadata.duration
				chapters = metadata.chapters

			} catch (ex: Exception) { Log.e("State", "State.Track.update", ex) }
		}
	}

	lateinit var queue: PlayQueue

	/** Who answers the steering wheel's media keys: the player or the head unit's multimedia app. */
	lateinit var mediaKeys: MediaKeys

	// the shared preferences keys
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
