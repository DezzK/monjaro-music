package com.github.dezzk.monjaro_music.app.remote

import com.github.dezzk.monjaro_music.BuildConfig
import com.github.dezzk.monjaro_music.api.MonjaroMusic
import com.github.dezzk.monjaro_music.api.PlayerClient
import com.github.dezzk.monjaro_music.api.RadioClient
import org.junit.Assert.assertEquals
import org.junit.Test
import org.w3c.dom.Document
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** The clients look for the services by names that this app's manifest has to spell the same way. */
class ApiManifestTest {

	private val app = parse("src/main/AndroidManifest.xml")
	private val api = parse("../api/src/main/AndroidManifest.xml")
	private val actions = mapOf(PlayerApiService::class.java to PlayerClient.ACTION, RadioApiService::class.java to RadioClient.ACTION)

	@Test
	fun clientsFindTheServices() {
		assertEquals(BuildConfig.APPLICATION_ID, MonjaroMusic.PACKAGE)
		assertEquals("\${musicPackage}", api.elements("package").first().name)
		for ((service, action) in actions) {
			assertEquals(action, serviceOf(service).elements("action").single().name)
			assertEquals("true", serviceOf(service).getAttribute("android:exported"))
		}
	}

	@Test
	fun onlyAppsWithTheSameKeyGetThrough() {
		val permission = app.documentElement.elements("permission").single()
		assertEquals("signature", permission.getAttribute("android:protectionLevel"))
		for (service in actions.keys) assertEquals(permission.name, serviceOf(service).getAttribute("android:permission"))
		// The two placeholders stand for the same package, see clientsFindTheServices.
		assertEquals(permission.name, api.documentElement.elements("uses-permission").single().name.replace("\${musicPackage}", "\${applicationId}"))
	}

	private fun serviceOf(type: Class<*>): Element =
		app.documentElement.elements("service").single { BuildConfig::class.java.`package`!!.name + it.name == type.name }

	private val Element.name: String get() = getAttribute("android:name")

	private fun Document.elements(tag: String) = documentElement.elements(tag)

	private fun Element.elements(tag: String): List<Element> =
		getElementsByTagName(tag).let { found -> (0 until found.length).map { found.item(it) as Element } }

	private fun parse(path: String): Document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(path))
}
