package com.github.dezzk.monjaro_music.radio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RadioBandTest {

	@Test
	fun bandsAreToldApartByTheirRanges() {
		assertEquals(RadioBand.FM, RadioBand.of(8750))
		assertEquals(RadioBand.FM, RadioBand.of(10800))
		assertEquals(RadioBand.AM, RadioBand.of(531))
		assertEquals(RadioBand.AM, RadioBand.of(1629))
		assertNull(RadioBand.of(0))
		assertNull(RadioBand.of(10810))
		// A DAB frequency, which the service also reports, is no band of this tuner.
		assertNull(RadioBand.of(174928))
	}

	@Test
	fun fmShowsMegahertzWithOneDecimal() {
		assertEquals("101.8", RadioBand.FM.format(10180))
		assertEquals("87.5", RadioBand.FM.format(8750))
		assertEquals("108.0", RadioBand.FM.format(10800))
	}

	@Test
	fun amShowsKilohertz() {
		assertEquals("873", RadioBand.AM.format(873))
	}

	@Test
	fun stepsReadInTheBandsOwnUnits() {
		assertEquals("0.1", RadioBand.FM.format(RadioBand.FM.step))
		assertEquals("9", RadioBand.AM.format(RadioBand.AM.step))
	}

	@Test
	fun scaleLabelsUseWholeUnits() {
		assertEquals("88", RadioBand.FM.formatWhole(8800))
		assertEquals("108", RadioBand.FM.formatWhole(10800))
		assertEquals("600", RadioBand.AM.formatWhole(600))
	}

	@Test
	fun fractionRunsFromOneEndToTheOther() {
		assertEquals(0F, RadioBand.FM.fraction(8750), 0F)
		assertEquals(1F, RadioBand.FM.fraction(10800), 0F)
		assertEquals(0.5F, RadioBand.AM.fraction(1080), 0F)
		assertEquals(0F, RadioBand.FM.fraction(0), 0F)
	}
}
