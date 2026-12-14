package com.github.dezzk.monjaro_music.data

import com.github.dezzk.monjaro_music.core.evt.EventBus
import com.github.dezzk.monjaro_music.core.ext.EMPTY

/**
 * Created by muhammad.mohsen on 2/11/2019.
 * event args for all playback events dispatched from different parts of the app.
 */

class SystemEvent(val source: Int, val type: Int, val extras: String = String.EMPTY) : EventBus.EventData()

object EventSource {
	const val LIBRARY = 1
	const val CONTROLS = 2
	const val SERVICE = 3
	const val NOTIFICATION = 4
	const val FRAGMENT = 6
	const val SESSION = 7
	const val SLEEP_TIMER = 8
	const val MINI_PLAYER = 9
}

object EventType {
	const val PLAY_ITEM = 0 // play a track and queue its folder; extras: the path
	const val PLAY_NEXT = 1
	const val PLAY_PREVIOUS = 2
	const val PLAY_SELECTED = 3 // play the queue from its start, after the library replaced it
	const val PLAY_FROM_QUEUE = 4 // play a track already in the queue; extras: the path

	const val PLAY = 10
	const val PAUSE = 11
	const val FF = 12
	const val RW = 13

	const val SEEK_UPDATE = 14
	const val SEEK_UPDATE_USER = 15 // a seek change that was initiated by the user (used to update the session playback state)
	const val PLAYBACK_SPEED = 17

	const val CYCLE_SHUFFLE = 20
	const val CYCLE_REPEAT = 21

	const val METADATA_UPDATE = 30 // event to update the metadata (album|artist|total duration)
	const val QUEUE_CHANGED = 31 // tracks were added to, removed from or reordered in the queue

	const val SLEEP_TIMER_TICK = 60 // SleepTimer.millisLeft has the time left
	const val SLEEP_TIMER_FINISH = 61

	const val APP_FOREGROUNDED = 70
}
