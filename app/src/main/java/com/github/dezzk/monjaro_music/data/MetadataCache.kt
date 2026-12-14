package com.github.dezzk.monjaro_music.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.github.dezzk.monjaro_music.data.files.Chapter
import com.github.dezzk.monjaro_music.data.files.TrackMetadata

class MetadataCache(context: Context) :
	SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

	override fun onCreate(db: SQLiteDatabase) {
		db.execSQL(CREATE_TABLE_METADATA_SQL)
	}

	// The table is only a cache: rows written before chapters were read would hide them, so a new
	// version starts empty and fills again as tracks are shown.
	override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
		db.execSQL("DROP TABLE IF EXISTS $TABLE_METADATA")
		onCreate(db)
	}

	override fun onDowngrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
		onUpgrade(db, oldVersion, newVersion)
	}

	fun saveMetadataToCache(path: String, size: Long, metadata: TrackMetadata) {
		val values = ContentValues().apply {
			put(KEY_ID, "$path:$size")
			put(KEY_TITLE, metadata.title)
			put(KEY_ARTIST, metadata.artist)
			put(KEY_ALBUM, metadata.album)
			put(KEY_DURATION, metadata.duration)
			put(KEY_CHAPTERS, Chapter.serialize(metadata.chapters))
		}
		writableDatabase.insertWithOnConflict(TABLE_METADATA, null, values, SQLiteDatabase.CONFLICT_REPLACE)
	}

	fun getCachedMetadata(path: String, size: Long): TrackMetadata? {
		readableDatabase.rawQuery(
			"SELECT $KEY_TITLE, $KEY_ARTIST, $KEY_ALBUM, $KEY_DURATION, $KEY_CHAPTERS FROM $TABLE_METADATA WHERE $KEY_ID = ?",
			arrayOf("$path:$size")
		).use { cursor ->
			if (!cursor.moveToFirst()) return null
			return TrackMetadata(
				cursor.getString(0),
				cursor.getString(1),
				cursor.getString(2),
				cursor.getLong(3),
				Chapter.deserialize(cursor.getString(4)),
			)
		}
	}

	companion object {
		private const val DATABASE_NAME = "metadata-cache.db"
		private const val DATABASE_VERSION = 2

		private const val TABLE_METADATA = "metadata"
		private const val KEY_ID = "id"
		private const val KEY_TITLE = "title"
		private const val KEY_ARTIST = "artist"
		private const val KEY_ALBUM = "album"
		private const val KEY_DURATION = "duration"
		private const val KEY_CHAPTERS = "chapters"

		private const val CREATE_TABLE_METADATA_SQL =
			"CREATE TABLE $TABLE_METADATA ($KEY_ID TEXT PRIMARY KEY, $KEY_TITLE TEXT, $KEY_ARTIST TEXT, $KEY_ALBUM TEXT, $KEY_DURATION INTEGER, $KEY_CHAPTERS TEXT)"
	}
}
