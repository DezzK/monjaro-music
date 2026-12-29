package com.github.dezzk.monjaro_music.app.widget

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BlurTest {

	private fun red(pixel: Int) = pixel shr 16 and 0xFF

	@Test
	fun evenPictureStaysAsItIs() {
		val pixels = IntArray(WIDTH * HEIGHT) { 0xFF336699.toInt() }
		assertArrayEquals(pixels, Blur.box(pixels, WIDTH, HEIGHT, 4))
	}

	@Test
	fun edgeBetweenTwoColorsBecomesSmooth() {
		val pixels = IntArray(WIDTH * HEIGHT) { if (it % WIDTH < WIDTH / 2) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
		val blurred = Blur.box(pixels, WIDTH, HEIGHT, 2)
		for (y in 0 until HEIGHT) {
			val row = List(WIDTH) { red(blurred[y * WIDTH + it]) }
			assertEquals("from black to white", row.sorted(), row)
			assertEquals(0, row.first())
			assertEquals(255, row.last())
			assertTrue("no step left in $row", row.zipWithNext { a, b -> b - a }.max() < 80)
		}
	}

	@Test
	fun blursAcrossRowsToo() {
		val pixels = IntArray(WIDTH * HEIGHT) { if (it / WIDTH < HEIGHT / 2) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
		val blurred = Blur.box(pixels, WIDTH, HEIGHT, 2)
		assertTrue(red(blurred[(HEIGHT / 2 - 1) * WIDTH]) in 60..195)
	}

	private companion object {
		const val WIDTH = 20
		const val HEIGHT = 14
	}
}
