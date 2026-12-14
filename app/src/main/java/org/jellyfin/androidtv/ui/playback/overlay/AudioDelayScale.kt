package org.jellyfin.androidtv.ui.playback.overlay

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.core.content.ContextCompat
import org.jellyfin.androidtv.R
import kotlin.math.abs

/**
 * Horizontal audio delay scale: ticks every step, labelled every second, the area between 0 and the current value
 * filled with the accent color and an animated knob on the current value.
 */
class AudioDelayScale(
	context: Context,
	private val maxMs: Int,
	private val stepMs: Int,
) : View(context) {
	private val density = context.resources.displayMetrics.density
	private val accent = ContextCompat.getColor(context, R.color.logo_gradient_stop)

	private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x40FFFFFF }
	private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
	private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = dp(2f) }
	private val knobPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
	private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent; alpha = 90 }
	private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
		textAlign = Paint.Align.CENTER
		textSize = dp(14f)
	}

	private var shownValue = 0f
	private var animator: ValueAnimator? = null

	private fun dp(value: Float) = value * density

	fun setValue(valueMs: Int, animate: Boolean) {
		animator?.cancel()
		if (!animate) {
			shownValue = valueMs.toFloat()
			invalidate()
			return
		}
		animator = ValueAnimator.ofFloat(shownValue, valueMs.toFloat()).apply {
			duration = 140
			interpolator = DecelerateInterpolator()
			addUpdateListener {
				shownValue = it.animatedValue as Float
				invalidate()
			}
			start()
		}
	}

	override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
		setMeasuredDimension(getDefaultSize(0, widthMeasureSpec), dp(52f).toInt())
	}

	override fun onDraw(canvas: Canvas) {
		val radius = dp(12f)
		val left = paddingLeft + radius
		val right = width - paddingRight - radius
		val trackY = dp(18f)
		fun xFor(valueMs: Float) = left + (valueMs + maxMs) / (2 * maxMs) * (right - left)

		val half = dp(3f)
		canvas.drawRoundRect(left, trackY - half, right, trackY + half, half, half, trackPaint)

		val zeroX = xFor(0f)
		val valueX = xFor(shownValue)
		canvas.drawRoundRect(minOf(zeroX, valueX), trackY - half, maxOf(zeroX, valueX), trackY + half, half, half, fillPaint)

		for (ms in -maxMs..maxMs step stepMs) {
			val x = xFor(ms.toFloat())
			val major = ms % 1000 == 0
			val reached = (ms >= 0 && ms <= shownValue) || (ms <= 0 && ms >= shownValue)
			tickPaint.color = if (reached && ms != 0) accent else if (major) 0xCCFFFFFF.toInt() else 0x55FFFFFF
			val tick = if (ms == 0) dp(14f) else if (major) dp(10f) else dp(5f)
			canvas.drawLine(x, trackY - tick, x, trackY + tick, tickPaint)

			if (major) {
				labelPaint.color = if (ms == 0) Color.WHITE else 0xAAFFFFFF.toInt()
				labelPaint.typeface = if (ms == 0) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
				val label = when {
					ms == 0 -> "0"
					ms > 0 -> "+${ms / 1000} s"
					else -> "−${abs(ms) / 1000} s"
				}
				canvas.drawText(label, x, trackY + dp(32f), labelPaint)
			}
		}

		canvas.drawCircle(valueX, trackY, radius + dp(6f), haloPaint)
		canvas.drawCircle(valueX, trackY, radius, knobPaint)
	}
}
