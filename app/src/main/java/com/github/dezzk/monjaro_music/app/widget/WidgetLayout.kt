package com.github.dezzk.monjaro_music.app.widget

import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Accent
import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Extra
import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Look
import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Progress
import java.io.Serializable
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** In dp, like every size here. */
data class WidgetSize(val width: Int, val height: Int) : Serializable

data class Box(val x: Int, val y: Int, val width: Int, val height: Int) {
	val right get() = x + width
	val bottom get() = y + height
}

enum class WidgetButton { PREVIOUS, PLAY, NEXT, SHUFFLE, REPEAT, BACK, FORWARD, QUIETER, LOUDER, FAVORITE, SOURCE }

data class PlacedButton(
	val button: WidgetButton,
	val box: Box,
	/** Stands on the cover, so it needs a ground of its own to be seen. */
	val onCover: Boolean = false,
)

data class TextLine(val box: Box, val font: Int, val lines: Int = 1, val centered: Boolean = false)

data class ProgressBar(
	val box: Box,
	/** Where a tap moves the track; null where the bar is too thin to aim at. */
	val seekArea: Box?,
)

data class ListPart(val header: TextLine, val rows: Box, val rowHeight: Int, val font: Int, val smallFont: Int)

/** What the layout has to know about the content to give it room. */
data class WidgetOutline(
	val radio: Boolean = false,
	/** Nothing to skip to: only the play button shows, and for the radio the way back to the music. */
	val alone: Boolean = false,
	val title: String = "",
	val hasSubtitle: Boolean = true,
	/** The track's length as it is shown, for the room it takes; empty when there is no track. */
	val length: String = "",
	val hasNext: Boolean = true,
	val hasList: Boolean = true,
	/** The widget can go over from the music to the radio and back. */
	val canSwitch: Boolean = true,
	/** A station is on the air, so there is something to star. */
	val hasStation: Boolean = true,
)

fun interface TextMeasure {
	fun width(text: String, font: Int): Float
}

/**
 * Where every part of a widget stands for its size, settings and content. The look follows the size
 * unless the settings fix it. When the room is short the extras go first; play always stays.
 */
class WidgetLayout private constructor(
	val size: WidgetSize,
	val look: Look,
	/** The cover fills the whole widget, and everything else stands over it. */
	val fullCover: Boolean,
	/** The height of the darkening under the texts over a full cover, from the lower edge up; 0 for none. */
	val scrimHeight: Int,
	val cover: Box?,
	val coverRadius: Int,
	val title: TextLine?,
	/** So small that the station's frequency stands in place of its name. */
	val titleIsFrequency: Boolean,
	val subtitle: TextLine?,
	val bar: ProgressBar?,
	val position: TextLine?,
	val length: TextLine?,
	val buttons: List<PlacedButton>,
	val next: TextLine?,
	val list: ListPart?,
) {
	companion object {
		fun of(size: WidgetSize, settings: WidgetSettings, outline: WidgetOutline, measure: TextMeasure): WidgetLayout {
			val chosen = lookOf(settings, size)
			// A list with nothing in it would leave half of the widget blank.
			val look = if (chosen == Look.LIST && !outline.hasList) Look.CARD else chosen
			return Builder(size, look, settings, outline, measure).build()
		}

		/** The look a widget of this [size] is set to have. */
		fun lookOf(settings: WidgetSettings, size: WidgetSize): Look = if (settings.look == Look.AUTO) lookFor(size) else settings.look

		/** The look that suits a size. */
		fun lookFor(size: WidgetSize): Look {
			val ratio = size.width.toDouble() / size.height
			return when {
				size.width >= LIST_MIN_WIDTH && size.height >= LIST_MIN_HEIGHT -> Look.LIST
				size.height >= STRIP_MAX_HEIGHT && ratio < TALL_MAX_RATIO -> Look.TALL
				ratio < SQUARE_MAX_RATIO -> Look.SQUARE
				size.height < STRIP_MAX_HEIGHT -> Look.STRIP
				else -> Look.CARD
			}
		}

		private const val LIST_MIN_WIDTH = 820
		private const val LIST_MIN_HEIGHT = 340
		private const val STRIP_MAX_HEIGHT = 150
		private const val TALL_MAX_RATIO = 0.78
		private const val SQUARE_MAX_RATIO = 1.45
	}

	/** The numbers come from the approved design: what suits each look was tried out there. */
	private class Builder(
		private val size: WidgetSize,
		private val look: Look,
		private val settings: WidgetSettings,
		private val outline: WidgetOutline,
		private val measure: TextMeasure,
	) {
		private val w = size.width.toDouble()
		private val h = size.height.toDouble()
		private val scale = settings.scale / 100.0

		private val radio = outline.radio
		private val hasBar = outline.length.isNotEmpty() && settings.progress != Progress.NONE
		private val hasNext = settings.next && outline.hasNext && !radio
		private val nextFont = max(18, (18 * scale).rounded())
		private val nextHeight = max(NEXT_HEIGHT, lineHeight(nextFont))

		// The extras that come in twos stand on both sides of the main buttons.
		private val pairs: List<Pair<WidgetButton, WidgetButton>> = if (outline.alone) emptyList() else settings.extras.sorted().mapNotNull {
			when (it) {
				Extra.MODES -> if (radio) null else WidgetButton.SHUFFLE to WidgetButton.REPEAT
				Extra.SKIP -> if (radio) null else WidgetButton.BACK to WidgetButton.FORWARD
				Extra.VOLUME -> WidgetButton.QUIETER to WidgetButton.LOUDER
				Extra.FAVORITE, Extra.SOURCE -> null
			}
		}

		// The others stand in the upper right corner.
		private val singles: List<WidgetButton> = settings.extras.sorted().mapNotNull {
			when (it) {
				Extra.FAVORITE -> WidgetButton.FAVORITE.takeIf { radio && !outline.alone && outline.hasStation }
				// Without a radio to connect to the switch is the way back to the music.
				Extra.SOURCE -> WidgetButton.SOURCE.takeIf { outline.canSwitch && (radio || !outline.alone) }
				Extra.MODES, Extra.SKIP, Extra.VOLUME -> null
			}
		}

		private val main = if (outline.alone) listOf(WidgetButton.PLAY) else listOf(WidgetButton.PREVIOUS, WidgetButton.PLAY, WidgetButton.NEXT)

		private val fullCover = look == Look.SQUARE && settings.cover && !radio
		private var scrimHeight = 0
		private var cover: Box? = null
		private var coverRadius = 0
		private var title: TextLine? = null
		private var titleIsFrequency = false
		private var subtitle: TextLine? = null
		private var bar: ProgressBar? = null
		private var position: TextLine? = null
		private var length: TextLine? = null
		private val buttons = ArrayList<PlacedButton>()
		private var next: TextLine? = null
		private var list: ListPart? = null

		fun build(): WidgetLayout {
			when (look) {
				Look.STRIP -> strip()
				Look.SQUARE -> if (min(w, h) < TIGHT_SIDE) playOnly() else square()
				Look.TALL -> tall()
				Look.LIST -> list()
				Look.CARD, Look.AUTO -> card()
			}
			return WidgetLayout(size, look, fullCover, scrimHeight, cover, coverRadius, title, titleIsFrequency, subtitle, bar, position, length, buttons, next, list)
		}

		// The looks

		/** Cover, texts and buttons in one row, the progress along the lower edge. */
		private fun strip() {
			val pad = (h * 0.12).rounded().coerceIn(8, 16)
			val inner = h - pad * 2
			var big = min(inner, (84 * scale).rounded().toDouble())
			val art = if (settings.cover && w >= 260) inner else 0.0
			val left = pad + (if (art > 0) art + 16 else 8.0)
			val room = w - left - pad
			val need = (180 * scale).rounded()
			if (room - need < big * 2.7) big = min(big, (66 * scale).rounded().toDouble())
			val used = row(left + min(need.toDouble(), room - big), h / 2, max(big, room - need), big, Align.END)

			if (art > 0) placeCover(pad.toDouble(), pad.toDouble(), art, radius = max(4, settings.radius - pad))
			val textWidth = room - used - 16
			if (textWidth >= 90) {
				var texts = Texts(min(inner * 0.36, w * 0.057).coerceIn(20.0, 28.0))
				if (texts.height > inner - 4) texts = texts.withoutSubtitle()
				texts.place(left, ((h - texts.height) / 2).rounded() - (if (hasBar) 2 else 0).toDouble(), textWidth)
			}
			if (hasBar) bar = ProgressBar(box(left, h - 10, w - left - max(pad.toDouble(), settings.radius * 0.6), 4.0), seekArea = null)
		}

		/** The cover on the left, everything else beside it. */
		private fun card() {
			val pad = (h * 0.1).rounded().coerceIn(12, 24)
			val inner = h - pad * 2
			val art = if (settings.cover) min(inner, (w * 0.42).rounded().toDouble()) else 0.0
			val left = pad + (if (art > 0) art + pad else 0.0)
			val width = w - left - pad
			if (art > 0) placeCover(pad.toDouble(), ((h - art) / 2).rounded().toDouble(), art, radius = max(6, settings.radius - pad + 4))

			var texts = Texts(min(inner * 0.17, width * 0.08).coerceIn(22.0, 34.0))
			val barHeight = if (hasBar) BAR_HEIGHT else 0
			// Room for one pair of extras matters more than large buttons.
			val withPair = if (pairs.isEmpty()) MAX_BIG else floor((width - 24) / 4.1)
			val big = (inner - texts.height - barHeight - 16).coerceIn(52.0, min((104 * scale).rounded().toDouble(), if (withPair >= 56) withPair else MAX_BIG).coerceAtLeast(52.0))
			var slim = false
			var free = inner - texts.height - big - barHeight
			if (free < 8 && hasBar) {
				slim = true
				free += BAR_HEIGHT - SLIM_BAR_HEIGHT
			}
			if (free < 0 && texts.hasSubtitle) {
				free += texts.subtitleHeight
				texts = texts.withoutSubtitle()
			}
			val more = hasNext && free >= 60
			if (more) free -= nextHeight

			val rows = 1 + (if (hasBar) 1 else 0) + (if (more) 1 else 0)
			val gap = min(28.0, max(0.0, free) / rows)
			var y = ((h - (inner - free) - gap * rows) / 2).rounded().toDouble()
			// Large corner buttons are taller than the texts and must not reach the line under them.
			val cornerY = min(y + (texts.height - CORNER_SIZE) / 2, y + texts.height + gap - cornerSide).coerceAtLeast(0.0)
			texts.place(left, y, width - corners(left + width + 8, cornerY, width - 180 * scale))
			y += texts.height + gap
			if (hasBar) {
				placeBar(left, y, width, slim)
				y += (if (slim) SLIM_BAR_HEIGHT else BAR_HEIGHT) + gap
			}
			row(left, y + big / 2, width, big, Align.CENTER, spread = true)
			y += big + gap
			if (more) placeNext(left, y, width)
		}

		/** The tiniest widget: one play button over the cover, and for the radio the frequency under it. */
		private fun playOnly() {
			val pad = squarePad()
			val big = (min(w, h) * 0.56).rounded().toDouble()
			val withFrequency = radio && !outline.alone && h >= 120
			put(WidgetButton.PLAY, (w - big) / 2, h / 2 - (if (withFrequency) 14 else 0) - big / 2, big)
			if (hasBar) bar = ProgressBar(box(pad + 4.0, h - pad - 4, w - pad * 2 - 8, SLIM_BAR_HEIGHT.toDouble()), seekArea = null)
			// A button of the cover's own color would be lost on it.
			if (fullCover && settings.accent == Accent.COVER) scrimHeight = (h * 1.5).rounded()
			if (!withFrequency) return
			titleIsFrequency = true
			// Letters are fitted to whole pixels, so their width does not grow evenly with the font.
			val font = ((22 * scale).rounded() downTo SMALLEST_FREQUENCY).first { it == SMALLEST_FREQUENCY || measure.width(WIDEST_FREQUENCY, it) <= w - 8 }
			val height = lineHeight(font)
			title = TextLine(box(4.0, h - pad - height + 2.0, w - 8, height.toDouble()), font, centered = true)
		}

		/** Music fills the square with its cover; the radio has its frequency tile on top. */
		private fun square() {
			val pad = squarePad()
			val big = (min(w, h) * 0.25 * scale).rounded().coerceIn(56, 100).toDouble()
			val texts = Texts((min(w, h) * 0.085).coerceIn(22.0, 32.0))
			val width = w - pad * 2
			val barY = h - pad - big - 14
			val textsY = (if (hasBar) barY else h - pad - big) - texts.height - 8
			val tile = min((textsY - pad * 2).rounded().toDouble(), width).takeIf { settings.cover && !fullCover && it >= 48 }

			// With nothing above them the texts and the buttons move up toward the middle.
			val free = if (fullCover || tile != null) 0.0 else textsY - pad
			row(pad.toDouble(), h - pad - big / 2 - (free / 6).rounded(), width, big, Align.CENTER, spread = true)
			if (hasBar) placeBar(pad + 2.0, barY - (free / 3).rounded(), width - 4, slim = true)
			val y = textsY - (free / 2).rounded()

			var textsWidth = width - 4
			when {
				fullCover -> {
					scrimHeight = (h - textsY + 70).rounded()
					if (w >= 260 && textsY > 84) corners(w - 12, 12.0, width * 0.6, onCover = true)
				}
				tile != null -> {
					placeCover(pad.toDouble(), pad.toDouble(), tile, width = width, radius = 12)
					if (tile >= 84 && width >= 240) corners(w - pad - 8, pad + 8.0, width * 0.4)
				}
				else -> textsWidth -= corners(w - pad, y + (texts.height - CORNER_SIZE) / 2, width - 180 * scale)
			}
			texts.place(pad + 2.0, y, textsWidth, centered = !fullCover && tile == null)
		}

		/** The cover on top, everything else under it. */
		private fun tall() {
			val pad = (w * 0.06).rounded().coerceIn(12, 24)
			val width = w - pad * 2
			val texts = Texts((w * 0.085).coerceIn(22.0, 32.0))
			val big = (w * 0.27 * scale).rounded().coerceIn(52, 104).toDouble()
			val more = hasNext && h >= 420
			val rest = texts.height + big + (if (hasBar) BAR_HEIGHT else 0) + (if (more) nextHeight else 0)
			val rows = 2 + (if (hasBar) 1 else 0) + (if (more) 1 else 0)
			val art = (if (settings.cover) min(width, h - pad * 2 - rest - rows * 10) else 0.0).takeIf { it >= 80 }
			val gaps = if (art != null) rows else rows - 1
			val gap = min(26.0, (h - pad * 2 - rest - (art ?: 0.0)) / gaps)
			var y = (h - rest - (art ?: 0.0) - gap * gaps) / 2
			if (art != null) {
				val x = (w - art) / 2
				placeCover(x, y, art, radius = max(8, settings.radius - pad + 6))
				if (radio) corners(x + art - 4, y + 4, art * 0.6) else corners(x + art - 8, y + 8, art * 0.6, onCover = true)
				y += art + gap
			}
			val taken = if (art == null) corners(w - pad + 8, y + (texts.height - CORNER_SIZE) / 2, width - 180 * scale) else 0.0
			texts.place(pad.toDouble(), y, width - taken)
			y += texts.height + gap
			if (hasBar) {
				placeBar(pad.toDouble(), y, width, slim = false)
				y += BAR_HEIGHT + gap
			}
			row(pad.toDouble(), y + big / 2, width, big, Align.CENTER, spread = true)
			y += big + gap
			if (more) placeNext(pad.toDouble(), y, width)
		}

		/** The player on the left, and beside it the queue, the chapters or the favorite stations. */
		private fun list() {
			val pad = 24
			val inner = h - pad * 2
			val width = (w * 0.5).rounded().coerceIn(360, 560).toDouble()
			val big = (inner * 0.27 * scale).rounded().coerceIn(72, 112).toDouble()
			val low = big + (if (hasBar) BAR_HEIGHT + 20 else 0) + 20
			val art = if (settings.cover) (inner - low).coerceIn(80.0, (width * 0.45).rounded().toDouble()) else 0.0
			val textsX = pad + (if (art > 0) art + 20 else 0.0)
			val textsWidth = width - (if (art > 0) art + 20 else 0.0)
			val oneLine = Texts(30.0)
			val texts = if (measure.width(outline.title, oneLine.font) > textsWidth) Texts(30.0, lines = 2) else oneLine
			val top = max(art, texts.height.toDouble())
			if (art > 0) placeCover(pad.toDouble(), pad.toDouble(), art, radius = 14)
			texts.place(textsX, pad + (top - texts.height) / 2, textsWidth)

			val gap = (inner - top - big - (if (hasBar) BAR_HEIGHT else 0)) / (if (hasBar) 2 else 1)
			var y = pad + top + gap
			if (hasBar) {
				placeBar(pad.toDouble(), y, width, slim = false)
				y += BAR_HEIGHT + gap
			}
			row(pad.toDouble(), y + big / 2, width, big, Align.CENTER, spread = true)

			val x = pad + width + 28
			val taken = corners(w - pad + 8, pad - 8.0, 160.0)
			val headerFont = (20 * scale).rounded()
			// The rows start under the corner buttons, which grow with the scale.
			val headerHeight = max(52, if (taken > 0) cornerSide - 8 else 0).toDouble()
			list = ListPart(
				header = TextLine(box(x + 12, pad.toDouble(), w - x - pad - 4 - taken, 40.0), headerFont),
				rows = box(x, pad + headerHeight, w - x - pad + 8, inner - headerHeight),
				rowHeight = (60 * scale).rounded(),
				font = (22 * scale).rounded(),
				smallFont = (18 * scale).rounded(),
			)
		}

		private fun squarePad() = (min(w, h) * 0.06).rounded().coerceIn(10, 20)

		// The parts

		/** The title and the line under it, as one block. */
		private inner class Texts(base: Double, private val lines: Int = 1, val hasSubtitle: Boolean = settings.artist && outline.hasSubtitle) {
			private val base = base
			val font = (base * scale).rounded()
			private val titleHeight = lineHeight(font) * lines
			private val subtitleFont = max(18, (base * scale * 0.72).rounded())
			val subtitleHeight = (subtitleFont * 1.3).rounded()
			val height = titleHeight + (if (hasSubtitle) subtitleHeight else 0)

			fun withoutSubtitle() = Texts(base, lines, hasSubtitle = false)

			fun place(x: Double, y: Double, width: Double, centered: Boolean = false) {
				title = TextLine(box(x, y, width, titleHeight.toDouble()), font, lines, centered)
				if (hasSubtitle) subtitle = TextLine(box(x, y + titleHeight, width, subtitleHeight.toDouble()), subtitleFont, centered = centered)
			}
		}

		private fun placeCover(x: Double, y: Double, height: Double, radius: Int, width: Double = height) {
			cover = box(x, y, width, height)
			coverRadius = radius
		}

		/** A [slim] bar is a line alone; the other has room for the times at its ends. */
		private fun placeBar(x: Double, y: Double, width: Double, slim: Boolean) {
			if (slim) {
				val line = box(x, y, width, SLIM_BAR_HEIGHT.toDouble())
				bar = ProgressBar(line, line.taller(SLIM_BAR_REACH))
				return
			}
			var lineX = x
			var lineWidth = width
			val font = max(16, (17 * scale).rounded())
			val textWidth = measure.width(outline.length, font).toDouble() + 2 // a digit may be wider than another
			if (settings.progress == Progress.TIME && width - (textWidth + BAR_TEXT_GAP) * 2 >= MIN_BAR_WIDTH) {
				val height = lineHeight(font)
				val textY = y + (BAR_HEIGHT - height) / 2.0
				position = TextLine(box(x, textY, textWidth, height.toDouble()), font)
				length = TextLine(box(x + width - textWidth, textY, textWidth, height.toDouble()), font)
				lineX += textWidth + BAR_TEXT_GAP
				lineWidth -= (textWidth + BAR_TEXT_GAP) * 2
			}
			val line = box(lineX, y + (BAR_HEIGHT - BAR_THICKNESS) / 2.0, lineWidth, BAR_THICKNESS.toDouble())
			bar = ProgressBar(line, line.taller(BAR_REACH))
		}

		private fun placeNext(x: Double, y: Double, width: Double) {
			next = TextLine(box(x, y, width, nextHeight.toDouble()), nextFont)
		}

		private fun put(button: WidgetButton, x: Double, y: Double, side: Double, onCover: Boolean = false) {
			buttons += PlacedButton(button, box(x, y, side, side), onCover)
		}

		private enum class Align { CENTER, END }

		/**
		 * The main buttons in one row around [middle], then as many pairs of extras as fit into [width],
		 * one of a pair on each side. A row at the end of a strip takes the single extras too. Returns
		 * how much of the width went.
		 */
		private fun row(x: Double, middle: Double, width: Double, largest: Double, align: Align, spread: Boolean = false): Double {
			// Three smaller buttons are better than two large ones.
			val fitting = floor((width - 12) / 2.68)
			val big = if (main.size == 3 && fitting >= 56) min(largest, fitting) else largest
			val small = max(48, (big * 0.84).rounded()).toDouble()
			val tiny = max(48, (big * 0.7).rounded()).toDouble()
			fun side(button: WidgetButton) = when (button) {
				WidgetButton.PLAY -> big
				in main -> small
				else -> tiny
			}

			var gap = 6.0
			fun total(row: List<WidgetButton>) = row.sumOf(::side) + gap * (row.size - 1)

			var row = main
			for (button in listOf(WidgetButton.PREVIOUS, WidgetButton.NEXT)) if (total(row) > width) row = row - button
			if (row.size == main.size) {
				for ((before, after) in pairs) {
					val grown = listOf(before) + row + after
					if (total(grown) > width) break
					row = grown
				}
				if (align == Align.END) for (button in singles.reversed()) {
					val grown = listOf(button) + row
					if (total(grown) <= width) row = grown
				}
			}
			if (spread && row.size > 1) gap = min(26.0, floor((width - total(row) + gap * (row.size - 1)) / (row.size - 1)))

			val taken = total(row)
			var at = if (align == Align.END) x + width - taken else x + (width - taken) / 2
			for (button in row) {
				put(button, at, middle - side(button) / 2, side(button))
				at += side(button) + gap
			}
			return taken
		}

		private val cornerSide = (CORNER_SIZE * scale.coerceIn(0.9, 1.2)).rounded()

		/** The single extras in a corner that ends at [right], as many as [room] holds. Returns the width they took. */
		private fun corners(right: Double, y: Double, room: Double, onCover: Boolean = false): Double {
			val side = cornerSide
			val gap = if (onCover) 6 else 0
			val fit = floor(room / side).toInt().coerceIn(0, singles.size)
			singles.takeLast(fit).forEachIndexed { i, button ->
				put(button, right - side * (fit - i) - gap * (fit - 1 - i), y, side.toDouble(), onCover)
			}
			return (fit * side).toDouble()
		}

		private fun lineHeight(font: Int) = (font * 1.2).rounded()

		private fun box(x: Double, y: Double, width: Double, height: Double) =
			Box(x.rounded(), y.rounded(), width.rounded().coerceAtLeast(0), height.rounded().coerceAtLeast(0))

		private fun Box.taller(by: Int) = Box(x, y - by, width, height + by * 2)
	}
}

private const val MAX_BIG = 104.0
/** Narrower or lower than this a square has room for one button only. */
private const val TIGHT_SIDE = 170
private const val WIDEST_FREQUENCY = "108.0 FM"
private const val SMALLEST_FREQUENCY = 12
private const val CORNER_SIZE = 56
private const val NEXT_HEIGHT = 26

private const val BAR_HEIGHT = 24
private const val BAR_THICKNESS = 8
private const val BAR_TEXT_GAP = 12
/** With less left between the times the bar goes without them. */
private const val MIN_BAR_WIDTH = 60
private const val SLIM_BAR_HEIGHT = 6
// How far above and below the line a tap still counts.
private const val BAR_REACH = 16
private const val SLIM_BAR_REACH = 11

private fun Double.rounded(): Int = Math.round(this).toInt()
