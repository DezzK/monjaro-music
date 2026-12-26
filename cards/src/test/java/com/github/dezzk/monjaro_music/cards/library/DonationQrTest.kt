package com.github.dezzk.monjaro_music.cards.library

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The app downloads the tip QR code by the name the Pages workflow writes it under. */
class DonationQrTest {

	// Unit tests run in the app module, one level below the repository root.
	private fun repoFile(path: String) = File("..", path).readText()

	@Test
	fun thePagesWorkflowWritesTheCodeTheAppDownloads() {
		val workflow = repoFile(".github/workflows/pages.yml")
		assertTrue(workflow.contains("> docs/${DonationQr.FILE_NAME}"))
	}

	@Test
	fun theAboutPageShowsTheSameCode() {
		val page = repoFile("docs/index.html")
		assertTrue(page.contains("src=\"${DonationQr.FILE_NAME}\""))
	}
}
