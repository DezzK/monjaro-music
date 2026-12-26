package com.github.dezzk.monjaro_music.api

import android.os.Parcel
import android.os.Parcelable
import android.os.SharedMemory

/**
 * File paths on their way to another app. A queue can hold thousands of them, more than one binder
 * call carries, so they travel in shared memory.
 */
class PathList(val paths: List<String>) : Parcelable {

	override fun describeContents(): Int = Parcelable.CONTENTS_FILE_DESCRIPTOR

	override fun writeToParcel(parcel: Parcel, flags: Int) {
		val content = Parcel.obtain()
		val bytes = try {
			content.writeStringList(paths)
			content.marshall()
		} finally {
			content.recycle()
		}
		SharedMemory.create(null, bytes.size).use { memory ->
			val buffer = memory.mapReadWrite()
			buffer.put(bytes)
			SharedMemory.unmap(buffer)
			memory.writeToParcel(parcel, flags)
		}
	}

	companion object {
		@JvmField
		val CREATOR = object : Parcelable.Creator<PathList> {
			override fun createFromParcel(parcel: Parcel): PathList = SharedMemory.CREATOR.createFromParcel(parcel).use { memory ->
				val buffer = memory.mapReadOnly()
				val bytes = ByteArray(memory.size).also { buffer.get(it) }
				SharedMemory.unmap(buffer)

				val content = Parcel.obtain()
				try {
					content.unmarshall(bytes, 0, bytes.size)
					content.setDataPosition(0)
					PathList(content.createStringArrayList().orEmpty())
				} finally {
					content.recycle()
				}
			}

			override fun newArray(size: Int): Array<PathList?> = arrayOfNulls(size)
		}
	}
}
