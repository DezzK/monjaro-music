package com.github.dezzk.monjaro_music.app.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoverColorTest {

	private fun cover(vararg parts: Pair<Int, Int>) = parts.flatMap { (color, count) -> List(count) { color } }.toIntArray()

	@Test
	fun colorWinsOverALargerGray() {
		assertEquals(ORANGE, CoverColor.of(cover(BLACK to 700, WHITE to 200, ORANGE to 100)))
		assertEquals("over a tinted gray", ORANGE, CoverColor.of(cover(0x6A7078 to 900, ORANGE to 30)))
	}

	@Test
	fun theLargerColorWins() {
		assertEquals(BLUE, CoverColor.of(cover(ORANGE to 200, BLUE to 300)))
	}

	@Test
	fun grayCoverHasNoColor() {
		assertNull(CoverColor.of(cover(BLACK to 500, WHITE to 300, 0x808285 to 200)))
		assertNull("a few bright pixels", CoverColor.of(cover(BLACK to 995, ORANGE to 5)))
		assertNull(CoverColor.of(IntArray(0)))
	}

	@Test
	fun everyColorCanBeReadOnEveryGround() {
		val steps = 0..255 step 51
		for (ground in listOf(BLACK, WHITE, 0x15191E, 0xEBF2FA, 0x777777)) for (red in steps) for (green in steps) for (blue in steps) {
			val color = CoverColor.readable(red shl 16 or (green shl 8) or blue, ground)
			assertTrue("%06X on %06X".format(color, ground), CoverColor.contrast(color, ground) >= 4.4)
		}
	}

	@Test
	fun readableColorIsLeftAlone() {
		assertEquals(BLUE, CoverColor.readable(BLUE, WHITE))
	}

	@Test
	fun contrastIsThatOfWcag() {
		assertEquals(21.0, CoverColor.contrast(BLACK, WHITE), 0.01)
		assertEquals(1.0, CoverColor.contrast(ORANGE, ORANGE), 0.0)
	}

	private companion object {
		const val BLACK = 0x000000
		const val WHITE = 0xFFFFFF
		const val ORANGE = 0xE07A1F
		const val BLUE = 0x1F4FA8
	}
}
