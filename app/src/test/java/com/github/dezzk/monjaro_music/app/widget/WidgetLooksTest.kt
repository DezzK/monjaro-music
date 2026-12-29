package com.github.dezzk.monjaro_music.app.widget

import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Look
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetLooksTest {

	@Test
	fun lookIsTriedAtASizeThatSuitsIt() {
		for (look in Look.entries - Look.AUTO) for (size in listOf(WidgetSize(620, 96), WidgetSize(320, 520), WidgetSize(1614, 204)))
			assertEquals("$look from $size", look, WidgetLayout.lookFor(look.trySize(size)))
	}

	@Test
	fun suitableSizeIsKept() {
		val size = WidgetSize(1614, 204)
		assertEquals(size, Look.CARD.trySize(size))
		assertEquals(size, Look.AUTO.trySize(size))
	}
}
