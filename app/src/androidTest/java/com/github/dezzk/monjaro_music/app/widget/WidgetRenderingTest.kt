package com.github.dezzk.monjaro_music.app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.github.dezzk.monjaro_music.R
import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Accent
import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Background
import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Extra
import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Ink
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

/**
 * Puts drawn widgets on a screen the way a launcher does, which refuses views and methods a widget
 * may not use. The pictures stay in the app's external files, to look at.
 */
@RunWith(AndroidJUnit4::class)
class WidgetRenderingTest {

	private val instrumentation = InstrumentationRegistry.getInstrumentation()
	private val context: Context = instrumentation.targetContext
	private val density = context.resources.displayMetrics.density
	private val renderer = WidgetRenderer(context) { path, side -> WidgetSample.cover(path, side, context) }
	private val folder = File(context.getExternalFilesDir(null), "widgets").apply { mkdirs() }

	private fun face(width: Int, height: Int, sample: WidgetSample, settings: WidgetSettings, night: Boolean) =
		WidgetFace(WidgetSize(width, height), settings, sample.content(settings, hasRadio = true, context), night)

	private fun draw(name: String, face: WidgetFace, sample: WidgetSample): Pair<WidgetRenderer.Drawn, View> {
		val drawn = renderer.draw(face, sample.player(context), WidgetIntents(context, 1).takeUnless { drawnAsPicture(face) })
		lateinit var view: View
		instrumentation.runOnMainSync {
			val parent = FrameLayout(context)
			view = drawn.views.apply(context, parent)
			parent.addView(view, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
			val width = Math.round(face.size.width * density)
			val height = Math.round(face.size.height * density)
			parent.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
			parent.layout(0, 0, width, height)
			val picture = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
			Canvas(picture).apply {
				if (face.settings.background == Background.NONE) drawColor(if (face.settings.ink == Ink.WHITE) 0xFF3D5A73.toInt() else 0xFFB9CBDA.toInt())
				parent.draw(this)
			}
			FileOutputStream(File(folder, "$name.png")).use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
		}
		return drawn to view
	}

	/** The list fills only inside a launcher; everywhere else its rows are part of the picture. */
	private fun drawnAsPicture(face: WidgetFace) = WidgetLayout.lookFor(face.size) == WidgetSettings.Look.LIST

	@Test
	fun everyLookShowsItsParts() {
		val every = WidgetSettings(extras = Extra.entries.toSet())
		val kinds = listOf(
			"default" to WidgetSettings(),
			"every" to every,
			"large" to every.copy(scale = 140, accent = Accent.COVER),
			"cover" to every.copy(background = Background.COVER, accent = Accent.AMBER),
			"white" to WidgetSettings(background = Background.NONE),
			"black" to WidgetSettings(background = Background.NONE, ink = Ink.BLACK),
			"thin" to WidgetSettings(opacity = 50),
		)
		for ((width, height) in SIZES) for (sample in WidgetSample.entries) for ((kind, settings) in kinds) for (night in listOf(true, false)) {
			val name = "${width}x$height-$sample-$kind-${if (night) "night" else "day"}"
			val face = face(width, height, sample, settings, night)
			val (drawn, view) = draw(name, face, sample)
			for (placed in drawn.layout.buttons) {
				val button = view.findViewById<View>(IMAGES.getValue(placed.button))
				assertEquals("$name: ${placed.button} is hidden", View.VISIBLE, (button.parent as View).visibility)
				assertEquals("$name: ${placed.button}", Math.round(placed.box.width * density), button.width)
			}
			// A frequency cut short is another station.
			if (drawn.layout.titleIsFrequency) assertEquals("$name: the frequency is cut", 0, view.findViewById<TextView>(R.id.widgetTitle).layout.getEllipsisCount(0))
		}
	}

	private companion object {
		val SIZES = listOf(620 to 96, 300 to 80, 620 to 200, 460 to 180, 320 to 320, 220 to 220, 140 to 140, 100 to 70, 320 to 520, 880 to 410)

		val IMAGES = mapOf(
			WidgetButton.PREVIOUS to R.id.widgetPrevious,
			WidgetButton.PLAY to R.id.widgetPlay,
			WidgetButton.NEXT to R.id.widgetNextTrack,
			WidgetButton.SHUFFLE to R.id.widgetShuffle,
			WidgetButton.REPEAT to R.id.widgetRepeat,
			WidgetButton.BACK to R.id.widgetBack,
			WidgetButton.FORWARD to R.id.widgetForward,
			WidgetButton.QUIETER to R.id.widgetQuieter,
			WidgetButton.LOUDER to R.id.widgetLouder,
			WidgetButton.FAVORITE to R.id.widgetFavorite,
			WidgetButton.SOURCE to R.id.widgetSource,
		)
	}
}
