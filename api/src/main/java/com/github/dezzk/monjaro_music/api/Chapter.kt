package com.github.dezzk.monjaro_music.api

/** One chapter of a track: where it starts and what the file calls it (may be empty). */
data class Chapter(val index: Int, val startTime: Long, val title: String)

// The lists below are sorted by start time.

/** The chapter playing at [position]. */
fun List<Chapter>.indexAt(position: Long): Int = indexOfLast { it.startTime <= position }.coerceAtLeast(0)

/** Where chapter [index] ends: the next one's start, or the end of the track. */
fun List<Chapter>.endOf(index: Int, trackDuration: Long): Long = getOrNull(index + 1)?.startTime ?: trackDuration

fun List<Chapter>.nextAfter(position: Long): Chapter? = firstOrNull { it.startTime > position }

/** "Previous" goes to the start of the current chapter unless it began less than [RESTART_AFTER_MILLIS] ago. */
fun List<Chapter>.previousFor(position: Long): Chapter? = lastOrNull { it.startTime < position - RESTART_AFTER_MILLIS }

/** "Previous" restarts the current chapter when it has played longer than this. */
private const val RESTART_AFTER_MILLIS = 5000L
