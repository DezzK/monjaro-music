package com.github.dezzk.monjaro_music.app.main

import org.junit.Assert.assertEquals
import org.junit.Test

class WindowLayoutTest {

	@Test
	fun fullScreenWithAndWithoutThePanel() {
		assertEquals(WindowLayout.FULL, WindowLayout.forWidth(1770))
		assertEquals(WindowLayout.FULL, WindowLayout.forWidth(1920))
	}

	@Test
	fun wideSplitWithAndWithoutThePanel() {
		assertEquals(WindowLayout.WIDE, WindowLayout.forWidth(1138))
		assertEquals(WindowLayout.WIDE, WindowLayout.forWidth(1236))
	}

	@Test
	fun narrowSplitWithAndWithoutThePanel() {
		assertEquals(WindowLayout.NARROW, WindowLayout.forWidth(620))
		assertEquals(WindowLayout.NARROW, WindowLayout.forWidth(672))
	}
}
