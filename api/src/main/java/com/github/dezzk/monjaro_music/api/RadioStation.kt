package com.github.dezzk.monjaro_music.api

import android.os.Parcel
import android.os.Parcelable

/**
 * A station, or what the tuner is on now, as the radio service describes it. The fields mirror the
 * service's RadioLocalInfo parcel, in its order. A station handed back to the service (to add or
 * drop a favorite) is written out with every field it came with. Between Monjaro Music and another
 * app it travels as the same parcel.
 */
data class RadioStation(
	val slideShowPath: String? = null,
	val ptyCode: Int = 0,
	val ptyName: String? = null,
	/** The service's frequency id, see [RadioBand]. */
	val frequency: Int = 0,
	val ensembleId: Int = 0,
	val serviceId: Int = 0,
	val componentId: Int = 0,
	val primaryFlag: Int = 0,
	val workStatus: Int = 0,
	val linkSource: Int = 0,
	val serviceLabel: String? = null,
	val frequencyLabel: String? = null,
	val componentLabel: String? = null,
	/** The RDS station name, up to 8 characters. */
	val psName: String? = null,
	val logoPath: String? = null,
	val programTime: Int = 0,
	val selected: Boolean = false,
	val radioText: String? = null,
	val titleText: String? = null,
	val albumText: String? = null,
	val artistText: String? = null,
	val favorite: Boolean = false,
	val onSignal: Boolean = true,
) : Parcelable {
	val band: RadioBand? get() = RadioBand.of(frequency)

	/** The RDS name, or empty: AM has no RDS, and FM stations may not send one. */
	val name: String get() = psName?.trim().orEmpty()

	/** The tuner is looking for the next station up or down the band. */
	val seeking: Boolean get() = workStatus == WORK_STATE_SEEK

	/** The service matches FM and AM stations by frequency alone. */
	fun sameAs(other: RadioStation): Boolean = frequency == other.frequency

	override fun describeContents(): Int = 0

	override fun writeToParcel(parcel: Parcel, flags: Int) {
		parcel.writeString(slideShowPath)
		parcel.writeInt(ptyCode)
		parcel.writeString(ptyName)
		parcel.writeInt(frequency)
		parcel.writeInt(ensembleId)
		parcel.writeInt(serviceId)
		parcel.writeInt(componentId)
		parcel.writeInt(primaryFlag)
		parcel.writeInt(workStatus)
		parcel.writeInt(linkSource)
		parcel.writeString(serviceLabel)
		parcel.writeString(frequencyLabel)
		parcel.writeString(componentLabel)
		parcel.writeString(psName)
		parcel.writeString(logoPath)
		parcel.writeInt(programTime)
		parcel.writeFlag(selected)
		parcel.writeString(radioText)
		parcel.writeString(titleText)
		parcel.writeString(albumText)
		parcel.writeString(artistText)
		parcel.writeFlag(favorite)
		parcel.writeFlag(onSignal)
	}

	companion object {
		/** The tuner's work state while it seeks; the service passes the tuner's states through. */
		const val WORK_STATE_SEEK = 6

		fun readFrom(parcel: Parcel) = RadioStation(
			slideShowPath = parcel.readString(),
			ptyCode = parcel.readInt(),
			ptyName = parcel.readString(),
			frequency = parcel.readInt(),
			ensembleId = parcel.readInt(),
			serviceId = parcel.readInt(),
			componentId = parcel.readInt(),
			primaryFlag = parcel.readInt(),
			workStatus = parcel.readInt(),
			linkSource = parcel.readInt(),
			serviceLabel = parcel.readString(),
			frequencyLabel = parcel.readString(),
			componentLabel = parcel.readString(),
			psName = parcel.readString(),
			logoPath = parcel.readString(),
			programTime = parcel.readInt(),
			selected = parcel.readFlag(),
			radioText = parcel.readString(),
			titleText = parcel.readString(),
			albumText = parcel.readString(),
			artistText = parcel.readString(),
			favorite = parcel.readFlag(),
			onSignal = parcel.readFlag(),
		)

		@JvmField
		val CREATOR = object : Parcelable.Creator<RadioStation> {
			override fun createFromParcel(parcel: Parcel): RadioStation = readFrom(parcel)
			override fun newArray(size: Int): Array<RadioStation?> = arrayOfNulls(size)
		}

		// The service writes its flags with Parcel.writeBoolean, which is an int on the wire. Android 9
		// has no public writeBoolean, so the app spells it out.
		private fun Parcel.writeFlag(value: Boolean) = writeInt(if (value) 1 else 0)

		private fun Parcel.readFlag(): Boolean = readInt() != 0
	}
}
