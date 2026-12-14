package com.github.dezzk.monjaro_music.data.files.chapters

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.rules.TemporaryFolder
import java.io.File

/** The chapters make-fixtures.sh writes into every fixture that has any. */
val FIXTURE_CHAPTERS = listOf(
	ParsedChapter(0, "Глава первая"),
	ParsedChapter(1250, "Вторая: «ёжик»"),
	ParsedChapter(3400, "Third"),
)

fun fixture(name: String): File {
	val url = requireNotNull(ChapterReaderTest::class.java.getResource("/chapters/$name")) { "Missing fixture $name" }
	return File(url.toURI())
}

/** Writes [bytes] to [name] in the folder, replacing an earlier file of that name. */
fun TemporaryFolder.fileWith(bytes: ByteArray, name: String): File = File(root, name).apply { writeBytes(bytes) }

fun String.latin1(): ByteArray = toByteArray(Charsets.ISO_8859_1)

fun ByteArray.indexOf(pattern: ByteArray, from: Int = 0): Int =
	(from..size - pattern.size).firstOrNull { at -> pattern.indices.all { this[at + it] == pattern[it] } } ?: -1

fun ByteArray.lastIndexOf(pattern: ByteArray): Int =
	(size - pattern.size downTo 0).firstOrNull { at -> pattern.indices.all { this[at + it] == pattern[it] } } ?: -1

fun ByteArray.overwrite(at: Int, replacement: ByteArray): ByteArray = copyOf().also { replacement.copyInto(it, at) }

/** Overwrites the one occurrence of [old] with [new], which must be as long. */
fun ByteArray.replaceUnique(old: String, new: String): ByteArray {
	val at = indexOf(old.latin1())
	assertTrue("$old not found", at >= 0)
	assertEquals("second occurrence of $old", -1, indexOf(old.latin1(), at + 1))
	return overwrite(at, new.latin1())
}
