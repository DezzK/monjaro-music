package com.github.dezzk.monjaro_music.app.widget

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import android.widget.RemoteViews
import androidx.annotation.LayoutRes
import com.github.dezzk.monjaro_music.api.MultimediaApp
import com.github.dezzk.monjaro_music.files.Moirai
import kotlin.math.min

/**
 * A widget with something made up on it, drawn by the same [WidgetRenderer] as the real ones. It
 * stands in the middle at its true size, or smaller when there is no room for that.
 */
class WidgetPicture @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : ViewGroup(context, attrs) {

	data class Subject(val size: WidgetSize, val settings: WidgetSettings, val sample: WidgetSample, val night: Boolean)

	private val renderer = WidgetRenderer(context) { path, side -> WidgetSample.cover(path, side, context) }

	private val hasRadio = MultimediaApp.hasRadio(context)

	private var wanted: Subject? = null
	private var drawing = false

	private var shownSize = WidgetSize(0, 0)
	@LayoutRes
	private var shownLayout = 0

	/** Subjects that come faster than they can be drawn are left out, all but the last. */
	fun show(subject: Subject) {
		if (subject == wanted) return
		wanted = subject
		if (!drawing) draw(subject)
	}

	/** How much smaller than in life a widget of this [size] stands here. */
	fun scaleOf(size: WidgetSize): Float =
		min(1F, min(roomWidth.toFloat() / px(size.width), roomHeight.toFloat() / px(size.height)))

	private val roomWidth get() = width - paddingLeft - paddingRight
	private val roomHeight get() = height - paddingTop - paddingBottom

	private fun draw(subject: Subject) {
		drawing = true
		Moirai.BG.post {
			val face = subject.sample.face(subject.size, subject.settings, subject.night, hasRadio, context)
			val views = face?.let { renderer.draw(it, subject.sample.player(context), intents = null).views }
			Moirai.MAIN.post {
				drawing = false
				put(views, subject.size)
				wanted?.takeIf { it != subject }?.let(::draw)
			}
		}
	}

	private fun put(views: RemoteViews?, size: WidgetSize) {
		val child: View? = getChildAt(0)
		when {
			views == null -> removeAllViews()
			child != null && views.layoutId == shownLayout -> views.reapply(context, child)
			else -> {
				removeAllViews()
				addView(views.apply(context, this))
				shownLayout = views.layoutId
			}
		}
		shownSize = size
		requestLayout()
	}

	private fun px(dp: Int): Int = Math.round(dp * resources.displayMetrics.density)

	override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
		getChildAt(0)?.measure(
			MeasureSpec.makeMeasureSpec(px(shownSize.width), MeasureSpec.EXACTLY),
			MeasureSpec.makeMeasureSpec(px(shownSize.height), MeasureSpec.EXACTLY),
		)
		setMeasuredDimension(getDefaultSize(suggestedMinimumWidth, widthMeasureSpec), getDefaultSize(suggestedMinimumHeight, heightMeasureSpec))
	}

	override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
		val child = getChildAt(0) ?: return
		val x = paddingLeft + (roomWidth - child.measuredWidth) / 2
		val y = paddingTop + (roomHeight - child.measuredHeight) / 2
		child.layout(x, y, x + child.measuredWidth, y + child.measuredHeight)
		val scale = scaleOf(shownSize)
		child.scaleX = scale
		child.scaleY = scale
	}
}
