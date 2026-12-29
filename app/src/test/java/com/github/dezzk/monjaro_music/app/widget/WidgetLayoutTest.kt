package com.github.dezzk.monjaro_music.app.widget

import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Extra
import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Look
import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Progress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetLayoutTest {

	private val music = WidgetOutline(title = "Open Highway", length = "3:45")
	private val book = WidgetOutline(title = "Глава 7. Переправа через реку", length = "1:31:40")
	private val radio = WidgetOutline(radio = true, title = "Ретро FM")
	private val noRadio = WidgetOutline(radio = true, alone = true, title = "Радио недоступно", hasStation = false)
	private val empty = WidgetOutline(alone = true, title = "Ничего не играет", hasNext = false, hasList = false)
	private val outlines = listOf(music, book, radio, noRadio, empty)

	private fun layout(width: Int, height: Int, outline: WidgetOutline = music, settings: WidgetSettings = WidgetSettings()) =
		WidgetLayout.of(WidgetSize(width, height), settings, outline) { text, font -> text.length * font * 0.55F }

	private val WidgetLayout.kinds get() = buttons.map { it.button }.toSet()

	@Test
	fun lookFollowsTheSize() {
		assertEquals(Look.STRIP, layout(620, 96).look)
		assertEquals(Look.CARD, layout(620, 200).look)
		assertEquals(Look.SQUARE, layout(320, 320).look)
		assertEquals(Look.TALL, layout(320, 520).look)
		assertEquals(Look.LIST, layout(880, 410).look)
		assertEquals(Look.STRIP, layout(620, 200, settings = WidgetSettings(look = Look.STRIP)).look)
	}

	@Test
	fun listNeedsSomethingToList() {
		assertNotNull(layout(880, 410).list)
		assertEquals(Look.CARD, layout(880, 410, empty).look)
	}

	/** Every size a launcher may give, at every scale the settings offer. */
	@Test
	fun nothingOverlapsOrSticksOut() {
		val problems = ArrayList<String>()
		val every = WidgetSettings(extras = Extra.entries.toSet())
		for (scale in WidgetSettings.SCALES) for (outline in outlines) for (settings in listOf(WidgetSettings(), every, every.copy(cover = false), every.copy(progress = Progress.LINE, artist = false)))
			for (width in 100..1700 step 40) for (height in 70..680 step 18) {
				val layout = layout(width, height, outline, settings.copy(scale = scale))
				problemsOf(layout).mapTo(problems) { "${layout.look} $width×$height at $scale%, ${outline.title}, ${settings.extras.size} extras: $it" }
			}
		assertTrue("${problems.size} problems, such as\n" + problems.shuffled(java.util.Random(1)).take(12).joinToString("\n"), problems.isEmpty())
	}

	private fun problemsOf(layout: WidgetLayout): List<String> {
		val problems = ArrayList<String>()
		val buttons = layout.buttons.map { it.button.name to it.box }
		val lines = listOf("title" to layout.title, "subtitle" to layout.subtitle, "position" to layout.position, "length" to layout.length,
			"next" to layout.next, "header" to layout.list?.header).mapNotNull { (name, line) -> line?.let { name to it } }
		val texts = lines.map { (name, line) -> name to line.box }
		val others = listOf("bar" to layout.bar?.box, "rows" to layout.list?.rows).mapNotNull { (name, box) -> box?.let { name to it } }

		for ((name, box) in buttons + texts + others + listOfNotNull(layout.cover?.let { "cover" to it }))
			if (box.x < -1 || box.y < -1 || box.right > layout.size.width + 1 || box.bottom > layout.size.height + 1) problems += "$name sticks out: $box"
		val parts = buttons + texts + others
		for (i in parts.indices) for (j in i + 1 until parts.size)
			if (parts[i].second.overlaps(parts[j].second)) problems += "${parts[i].first} ${parts[i].second} is over ${parts[j].first} ${parts[j].second}"
		for ((name, line) in lines)
			if (line.box.height < line.font * line.lines * ROBOTO_LINE - 1) problems += "$name is cut off: ${line.lines} × ${line.font} in ${line.box}"
		if (WidgetButton.PLAY !in layout.kinds) problems += "no play button"
		return problems
	}

	/** Touching by a rounded pixel, or by the empty edge of a round button, does not count. */
	private fun Box.overlaps(other: Box): Boolean =
		x < other.right - SLACK && other.x < right - SLACK && y < other.bottom - SLACK && other.y < bottom - SLACK

	@Test
	fun extrasGoFirstWhenTheRoomIsShort() {
		val every = WidgetSettings(extras = Extra.entries.toSet())
		assertTrue(layout(880, 200, settings = every).kinds.containsAll(listOf(WidgetButton.SHUFFLE, WidgetButton.REPEAT, WidgetButton.BACK, WidgetButton.FORWARD)))
		assertEquals(setOf(WidgetButton.PLAY), layout(110, 80, settings = every).kinds)
	}

	@Test
	fun largeButtonsShrinkBeforeOneIsLost() {
		val large = WidgetSettings(scale = 140)
		for (size in listOf(320 to 520, 220 to 220)) {
			val kinds = layout(size.first, size.second, settings = large).kinds
			assertTrue("$size: $kinds", kinds.containsAll(listOf(WidgetButton.PREVIOUS, WidgetButton.PLAY, WidgetButton.NEXT)))
		}
	}

	@Test
	fun pairsStayWhole() {
		val every = WidgetSettings(extras = Extra.entries.toSet())
		val pairs = listOf(WidgetButton.SHUFFLE to WidgetButton.REPEAT, WidgetButton.BACK to WidgetButton.FORWARD, WidgetButton.QUIETER to WidgetButton.LOUDER)
		for (width in 100..1700 step 10) for ((one, other) in pairs) {
			val kinds = layout(width, 200, settings = every).kinds
			assertEquals("$one at $width", one in kinds, other in kinds)
		}
	}

	@Test
	fun radioHasItsOwnButtons() {
		val every = WidgetSettings(extras = Extra.entries.toSet())
		val kinds = layout(620, 200, radio, every).kinds
		assertTrue(WidgetButton.FAVORITE in kinds && WidgetButton.SOURCE in kinds)
		assertTrue(WidgetButton.SHUFFLE !in kinds && WidgetButton.BACK !in kinds)
		assertNull(layout(620, 200, radio).bar)
	}

	@Test
	fun withoutRadioOnlyTheWayBackStays() {
		assertEquals(setOf(WidgetButton.PLAY, WidgetButton.SOURCE), layout(620, 200, noRadio).kinds)
		assertEquals(setOf(WidgetButton.PLAY), layout(620, 200, empty).kinds)
	}

	@Test
	fun switchNeedsSomewhereToGo() {
		assertTrue(WidgetButton.SOURCE in layout(620, 200).kinds)
		assertTrue(WidgetButton.SOURCE !in layout(620, 200, music.copy(canSwitch = false)).kinds)
	}

	@Test
	fun thinBarsTakeNoTaps() {
		assertNotNull(layout(620, 200).bar?.seekArea)
		assertNotNull(layout(320, 320).bar?.seekArea)
		assertNull(layout(620, 96).bar!!.seekArea)
		assertNull(layout(120, 120).bar!!.seekArea)
	}

	@Test
	fun longTitleTakesTwoLinesBesideTheList() {
		assertEquals(1, layout(880, 410).title!!.lines)
		assertEquals(2, layout(880, 410, music.copy(title = "A title that is much too long for one line")).title!!.lines)
	}

	private companion object {
		const val SLACK = 4
		/** From the top of the highest letter to the bottom of the lowest one, as a share of the text size. */
		const val ROBOTO_LINE = 1.17
	}
}
