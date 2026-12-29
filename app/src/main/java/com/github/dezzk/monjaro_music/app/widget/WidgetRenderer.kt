package com.github.dezzk.monjaro_music.app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.TypefaceSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.ColorInt
import androidx.annotation.DrawableRes
import androidx.annotation.IdRes
import androidx.annotation.LayoutRes
import androidx.core.content.ContextCompat
import com.github.dezzk.monjaro_music.R
import com.github.dezzk.monjaro_music.api.PlayerState
import com.github.dezzk.monjaro_music.api.RepeatMode
import com.github.dezzk.monjaro_music.app.widget.WidgetPalette.Ground
import com.github.dezzk.monjaro_music.app.widget.WidgetPalette.Shadow
import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Background
import com.github.dezzk.monjaro_music.app.widget.WidgetSettings.Tap
import com.github.dezzk.monjaro_music.cards.TrackPart
import com.github.dezzk.monjaro_music.cards.formatDuration
import kotlin.math.max
import com.github.dezzk.monjaro_music.cards.R as CardsR

/** Everything that decides how a widget looks but its progress, which moves by itself. */
data class WidgetFace(
	val size: WidgetSize,
	val settings: WidgetSettings,
	val content: WidgetContent,
	/** The car shows its night colors. */
	val night: Boolean,
)

/** How far the progress bar has come, no finer than it can be seen. */
data class WidgetProgress(
	/** From 0 to [FULL]. */
	val level: Int,
	/** "1:24", or empty where the widget has no room for it. */
	val position: String,
) {
	companion object {
		const val FULL = 10_000
		val NONE = WidgetProgress(0, "")
	}
}

/** Turns a [WidgetFace] into views a launcher can show. Reads covers and draws pictures: call it off the main thread. */
class WidgetRenderer(
	private val context: Context,
	/** The cover of the track at a path, no smaller than so many pixels; null when it has none. */
	private val coverOf: (String, Int) -> Bitmap?,
) {
	private val density = context.resources.displayMetrics.density
	private val art = WidgetArt(density)
	private val textPaint = Paint().apply { typeface = MEDIUM }

	/** A drawn widget: its views, and what it takes to move its progress and to fill its list later. */
	class Drawn(val face: WidgetFace, val views: RemoteViews, @LayoutRes val root: Int, val layout: WidgetLayout, val rows: WidgetRows?)

	/** Without [intents] the widget is a picture: it answers no touch, and its list has as many rows as fit. */
	fun draw(face: WidgetFace, progress: PlayerState, intents: WidgetIntents?): Drawn = Drawing(face, intents).draw(progress)

	fun progressOf(layout: WidgetLayout, state: PlayerState): WidgetProgress {
		val bar = layout.bar ?: return WidgetProgress.NONE
		val part = TrackPart.of(state)
		if (part.length == 0L) return WidgetProgress.NONE
		val played = part.progress(state.position)
		val pixels = max(1, px(bar.box.width))
		val filled = Math.round(played * pixels / part.length.toFloat())
		return WidgetProgress(filled * WidgetProgress.FULL / pixels, if (layout.position != null) formatDuration(played) else "")
	}

	/** Only the progress, for a widget that already shows the rest of [drawn]. */
	fun progressViews(drawn: Drawn, progress: WidgetProgress) = RemoteViews(context.packageName, drawn.root).apply { showProgress(progress) }

	private fun RemoteViews.showProgress(progress: WidgetProgress) {
		setInt(R.id.widgetBarFill, "setImageLevel", progress.level)
		setTextViewText(R.id.widgetPosition, progress.position)
	}

	private fun px(dp: Int): Int = Math.round(dp * density)

	/** One drawing. Every property is set every time: the launcher puts the new values on the views it already has. */
	private inner class Drawing(private val face: WidgetFace, private val intents: WidgetIntents?) {
		private val settings = face.settings
		private val content = face.content
		private val layout = WidgetLayout.of(face.size, settings, content.outline) { text, font ->
			textPaint.textSize = font.toFloat()
			textPaint.measureText(text)
		}
		private val width = px(face.size.width)
		private val height = px(face.size.height)
		private val radius = settings.radius * density

		private val cover: Bitmap? = if (content.coverPath.isEmpty() || !needsCover()) null else coverOf(content.coverPath, coverSide())
		// The radio and tracks without a cover have nothing to blur.
		private val blurred = !layout.fullCover && settings.background == Background.COVER && cover != null
		private val ground = when {
			layout.fullCover || blurred -> Ground.PICTURE
			settings.background == Background.NONE -> Ground.WALLPAPER
			else -> Ground.CARD
		}
		private val palette = WidgetPalette.of(settings, ground, face.night, cover, context)
		private val root = when (palette.shadow) {
			Shadow.NONE -> R.layout.widget
			Shadow.DARK -> R.layout.widget_shadow_dark
			Shadow.LIGHT -> R.layout.widget_shadow_light
		}
		private val views = RemoteViews(context.packageName, root)

		private fun needsCover() = layout.fullCover || layout.cover != null || settings.background == Background.COVER || settings.accent == WidgetSettings.Accent.COVER

		private fun coverSide(): Int {
			if (layout.fullCover) return max(width, height).coerceAtMost(MAX_COVER_SIDE)
			return max(px(layout.cover?.height ?: 0), SMALL_COVER_SIDE).coerceAtMost(MAX_COVER_SIDE)
		}

		fun draw(progress: PlayerState): Drawn {
			views.setInt(R.id.widgetStrut, "setMinWidth", width)
			views.setInt(R.id.widgetStrut, "setMinHeight", height)
			background()
			cover()
			texts()
			bar(progressOf(layout, progress))
			for (button in WidgetButton.entries) button(button)
			val rows = list()
			// The cover, the texts and the empty places between the buttons.
			views.setOnClickPendingIntent(R.id.widget, if (settings.tap == Tap.NOTHING) null else intents?.of(WidgetCommand.Open(settings.tap)))
			return Drawn(face, views, root, layout, rows)
		}

		private fun background() {
			show(R.id.widgetCard, ground == Ground.CARD)
			if (ground == Ground.CARD) {
				views.setInt(R.id.widgetCard, "setImageLevel", settings.radius)
				tint(R.id.widgetCard, palette.card.withAlpha(settings.opacity / 100F))
			}

			show(R.id.widgetPicture, ground == Ground.PICTURE)
			if (ground != Ground.PICTURE) return
			val picture = if (layout.fullCover) art.full(cover ?: placeholder(), width, height, radius, color(R.color.widgetScrim), layout.scrimHeight * density)
			else art.blurred(cover!!, width, height, radius, color(R.color.widgetBlurDim))
			views.setImageViewBitmap(R.id.widgetPicture, picture)
			views.setInt(R.id.widgetPicture, "setImageAlpha", if (layout.fullCover) OPAQUE else OPAQUE * settings.opacity / 100)
		}

		private fun cover() {
			val box = layout.cover
			place(R.id.widgetCoverSlot, box)
			if (box == null) return
			val radius = layout.coverRadius * density
			views.setImageViewBitmap(R.id.widgetCover,
				if (content.radio) art.tile(px(box.width), px(box.height), radius, palette.tile, palette.accent, content.frequency, content.band)
				else art.rounded(cover ?: placeholder(), px(box.width), px(box.height), radius))
		}

		private fun placeholder(): Bitmap {
			val picture = ContextCompat.getDrawable(context, CardsR.drawable.cover_placeholder)!!
			return Bitmap.createBitmap(SMALL_COVER_SIDE, SMALL_COVER_SIDE, Bitmap.Config.ARGB_8888).also {
				picture.setBounds(0, 0, it.width, it.height)
				picture.draw(Canvas(it))
			}
		}

		private fun texts() {
			val title = if (layout.titleIsFrequency) context.getString(CardsR.string.radioFrequency, content.frequency, content.band) else content.title
			text(R.id.widgetTitleSlot, R.id.widgetTitle, layout.title, medium(title), if (content.titleMuted) palette.textSecondary else palette.text)
			text(R.id.widgetSubtitleSlot, R.id.widgetSubtitle, layout.subtitle, content.subtitle, palette.textSecondary)
			// The position itself comes with the progress.
			text(R.id.widgetPositionSlot, R.id.widgetPosition, layout.position, null, palette.textSecondary)
			text(R.id.widgetLengthSlot, R.id.widgetLength, layout.length, content.length, palette.textSecondary, Gravity.END)
			val next = SpannableStringBuilder(context.getString(R.string.widgetNext))
				.append(content.next, ForegroundColorSpan(palette.text), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
			text(R.id.widgetNextSlot, R.id.widgetNext, layout.next, next, palette.textSecondary)
		}

		private fun text(@IdRes slot: Int, @IdRes view: Int, line: TextLine?, text: CharSequence?, @ColorInt color: Int, side: Int = Gravity.START) {
			place(slot, line?.box)
			if (line == null) return
			views.setInt(slot, "setGravity", Gravity.CENTER_VERTICAL or if (line.centered) Gravity.CENTER_HORIZONTAL else side)
			if (text != null) views.setTextViewText(view, text)
			views.setTextColor(view, color)
			views.setTextViewTextSize(view, TypedValue.COMPLEX_UNIT_PX, line.font * density)
			views.setInt(view, "setMaxLines", line.lines)
		}

		private fun bar(progress: WidgetProgress) {
			val bar = layout.bar
			place(R.id.widgetBarSlot, bar?.box)
			tint(R.id.widgetBar, palette.track)
			tint(R.id.widgetBarFill, palette.fill)
			views.showProgress(progress)

			place(R.id.widgetSeekSlot, bar?.seekArea.takeIf { intents != null })
			if (bar?.seekArea == null || intents == null) return
			for ((step, view) in SEEK_VIEWS.withIndex()) views.setOnClickPendingIntent(view, intents.of(WidgetCommand.Seek(step)))
		}

		private fun button(button: WidgetButton) {
			val views = VIEWS.getValue(button)
			val placed = layout.buttons.firstOrNull { it.button == button }
			place(views.slot, placed?.box)
			if (placed == null) return

			val play = button == WidgetButton.PLAY
			val main = play || button == WidgetButton.PREVIOUS || button == WidgetButton.NEXT
			val active = when (button) {
				WidgetButton.SHUFFLE -> content.shuffle
				WidgetButton.REPEAT -> content.repeat != RepeatMode.OFF
				WidgetButton.FAVORITE -> content.favorite == true
				else -> false
			}
			// Right on the wallpaper an active button is told by its ground, elsewhere by its color.
			val bare = ground == Ground.WALLPAPER
			val back = when {
				play -> palette.accent
				placed.onCover -> color(R.color.widgetScrim).withAlpha(0.55F)
				bare && active -> palette.highlight
				else -> Color.TRANSPARENT
			}
			val front = when {
				play -> palette.onAccent
				placed.onCover -> color(R.color.widgetInkWhite)
				active && !bare -> palette.accent
				else -> palette.icon
			}
			val shadow = if (play || placed.onCover) Color.TRANSPARENT else palette.shadow.color
			val side = px(placed.box.width)
			val icon = iconOf(button)
			this.views.setImageViewBitmap(views.image, if (icon == null) art.button(side, back, shadow, front, skipLabel(button)) else {
				val share = if (play) 0.54F else if (main) 0.56F else 0.5F
				art.button(side, back, shadow, Math.round(side * share), ContextCompat.getDrawable(context, icon)!!.mutate().apply { setTint(front) })
			})
			this.views.setContentDescription(views.image, describe(button))
			val command = if (play && content.empty) WidgetCommand.Open(Tap.PLAYER, byButton = true) else WidgetCommand.Press(button)
			this.views.setOnClickPendingIntent(views.image, intents?.of(command))
		}

		/** Null for the buttons with a number on them. */
		@DrawableRes
		private fun iconOf(button: WidgetButton): Int? = when (button) {
			WidgetButton.PLAY -> if (content.playing) CardsR.drawable.ic_pause else CardsR.drawable.ic_play
			WidgetButton.PREVIOUS -> if (content.radio) CardsR.drawable.ic_seek_prev else CardsR.drawable.ic_prev
			WidgetButton.NEXT -> if (content.radio) CardsR.drawable.ic_seek_next else CardsR.drawable.ic_next
			WidgetButton.SHUFFLE -> CardsR.drawable.ic_shuffle
			WidgetButton.REPEAT -> if (content.repeat == RepeatMode.ONE) CardsR.drawable.ic_repeat_one else CardsR.drawable.ic_repeat
			WidgetButton.BACK, WidgetButton.FORWARD -> null
			WidgetButton.QUIETER -> R.drawable.ic_widget_quieter
			WidgetButton.LOUDER -> R.drawable.ic_widget_louder
			WidgetButton.FAVORITE -> if (content.favorite == true) CardsR.drawable.ic_star else CardsR.drawable.ic_star_outline
			WidgetButton.SOURCE -> if (content.radio) CardsR.drawable.ic_note else CardsR.drawable.ic_radio
		}

		private fun skipLabel(button: WidgetButton): String = (if (button == WidgetButton.BACK) "−" else "+") + content.skipSeconds

		private fun describe(button: WidgetButton): String = when (button) {
			WidgetButton.PLAY -> context.getString(if (content.empty) CardsR.string.cdOpenPlayer else if (content.playing) CardsR.string.cdPause else CardsR.string.cdPlay)
			WidgetButton.PREVIOUS -> context.getString(if (content.radio) CardsR.string.cdPreviousStation else CardsR.string.cdPrevious)
			WidgetButton.NEXT -> context.getString(if (content.radio) CardsR.string.cdNextStation else CardsR.string.cdNext)
			WidgetButton.SHUFFLE -> context.getString(CardsR.string.cdShuffle)
			WidgetButton.REPEAT -> context.getString(CardsR.string.cdRepeat)
			WidgetButton.BACK -> context.getString(R.string.cdWidgetSkipBack, content.skipSeconds)
			WidgetButton.FORWARD -> context.getString(R.string.cdWidgetSkipForward, content.skipSeconds)
			WidgetButton.QUIETER -> context.getString(R.string.cdWidgetQuieter)
			WidgetButton.LOUDER -> context.getString(R.string.cdWidgetLouder)
			WidgetButton.FAVORITE -> context.getString(if (content.favorite == true) CardsR.string.cdRemoveFavorite else CardsR.string.cdAddFavorite)
			WidgetButton.SOURCE -> context.getString(if (content.radio) R.string.cdWidgetToMusic else R.string.cdWidgetToRadio)
		}

		private fun list(): WidgetRows? {
			val part = layout.list
			val list = content.list
			place(R.id.widgetListSlot, part?.rows)
			text(R.id.widgetHeaderSlot, R.id.widgetHeader, part?.header, list?.let { medium(context.getString(it.title)) }, palette.accent)
			if (part == null || list == null) return null

			val rows = WidgetRows(list, WidgetRows.Style(
				root = when (palette.shadow) {
					Shadow.NONE -> R.layout.widget_row
					Shadow.DARK -> R.layout.widget_row_shadow_dark
					Shadow.LIGHT -> R.layout.widget_row_shadow_light
				},
				height = px(part.rowHeight),
				font = part.font * density,
				smallFont = part.smallFont * density,
				text = palette.text,
				textSecondary = palette.textSecondary,
				highlight = palette.highlight,
			))
			show(R.id.widgetList, intents != null)
			show(R.id.widgetSampleRows, intents == null)
			if (intents != null) {
				views.setRemoteAdapter(R.id.widgetList, WidgetRowsService.intent(intents.id, context))
				views.setPendingIntentTemplate(R.id.widgetList, intents.rowTemplate)
			} else {
				views.removeAllViews(R.id.widgetSampleRows)
				for (position in 0 until minOf(list.size, part.rows.height / part.rowHeight)) views.addView(R.id.widgetSampleRows, rows.views(position, null, context))
			}
			return rows
		}

		// Helpers

		/** Puts a slot's content into [box] by the slot's padding; hides the slot when there is none. */
		private fun place(@IdRes slot: Int, box: Box?) {
			show(slot, box != null)
			if (box != null) views.setViewPadding(slot, px(box.x), px(box.y), width - px(box.right), height - px(box.bottom))
		}

		private fun show(@IdRes view: Int, shown: Boolean) = views.setViewVisibility(view, if (shown) View.VISIBLE else View.GONE)

		private fun tint(@IdRes view: Int, @ColorInt color: Int) = views.tint(view, color)

		private fun color(id: Int) = ContextCompat.getColor(context, id)

		private fun medium(text: String): CharSequence =
			SpannableStringBuilder().append(text, TypefaceSpan(MEDIUM_FAMILY), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
	}

	private class ButtonViews(@IdRes val slot: Int, @IdRes val image: Int)

	private companion object {
		const val OPAQUE = 255
		const val MEDIUM_FAMILY = "sans-serif-medium"
		val MEDIUM: Typeface = Typeface.create(MEDIUM_FAMILY, Typeface.NORMAL)

		// Larger ones are only stretched: a cover rarely has more to show.
		const val MAX_COVER_SIDE = 800
		const val SMALL_COVER_SIDE = 200

		val VIEWS = mapOf(
			WidgetButton.PREVIOUS to ButtonViews(R.id.widgetPreviousSlot, R.id.widgetPrevious),
			WidgetButton.PLAY to ButtonViews(R.id.widgetPlaySlot, R.id.widgetPlay),
			WidgetButton.NEXT to ButtonViews(R.id.widgetNextTrackSlot, R.id.widgetNextTrack),
			WidgetButton.SHUFFLE to ButtonViews(R.id.widgetShuffleSlot, R.id.widgetShuffle),
			WidgetButton.REPEAT to ButtonViews(R.id.widgetRepeatSlot, R.id.widgetRepeat),
			WidgetButton.BACK to ButtonViews(R.id.widgetBackSlot, R.id.widgetBack),
			WidgetButton.FORWARD to ButtonViews(R.id.widgetForwardSlot, R.id.widgetForward),
			WidgetButton.QUIETER to ButtonViews(R.id.widgetQuieterSlot, R.id.widgetQuieter),
			WidgetButton.LOUDER to ButtonViews(R.id.widgetLouderSlot, R.id.widgetLouder),
			WidgetButton.FAVORITE to ButtonViews(R.id.widgetFavoriteSlot, R.id.widgetFavorite),
			WidgetButton.SOURCE to ButtonViews(R.id.widgetSourceSlot, R.id.widgetSource),
		)

		/** The [WidgetCommand.SEEK_STEPS] places of the progress bar, from left to right. */
		val SEEK_VIEWS = intArrayOf(
			R.id.widgetSeek0, R.id.widgetSeek1, R.id.widgetSeek2, R.id.widgetSeek3, R.id.widgetSeek4,
			R.id.widgetSeek5, R.id.widgetSeek6, R.id.widgetSeek7, R.id.widgetSeek8, R.id.widgetSeek9,
			R.id.widgetSeek10, R.id.widgetSeek11, R.id.widgetSeek12, R.id.widgetSeek13, R.id.widgetSeek14,
			R.id.widgetSeek15, R.id.widgetSeek16, R.id.widgetSeek17, R.id.widgetSeek18, R.id.widgetSeek19,
		)
	}
}

/** Colors a white picture. A see-through [color] has to be split: the filter alone would lay it over the white. */
fun RemoteViews.tint(@IdRes view: Int, @ColorInt color: Int) {
	setInt(view, "setColorFilter", color.withAlpha(1F))
	setInt(view, "setImageAlpha", Color.alpha(color))
}
