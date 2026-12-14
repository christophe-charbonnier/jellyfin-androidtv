package org.jellyfin.androidtv.ui.playback.overlay.action

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.playback.PlaybackController
import org.jellyfin.androidtv.ui.playback.overlay.AudioDelayScale
import org.jellyfin.androidtv.ui.playback.overlay.CustomPlaybackTransportControlGlue
import org.jellyfin.androidtv.ui.playback.overlay.VideoPlayerAdapter

class AudioDelayAction(
	context: Context,
	customPlaybackTransportControlGlue: CustomPlaybackTransportControlGlue,
) : CustomAction(context, customPlaybackTransportControlGlue) {
	companion object {
		const val MAX_DELAY_MS = 2000
		private const val STEP_MS = 100

		// Each change makes the video resync, so wait for the user to stop pressing before applying
		private const val APPLY_DEBOUNCE_MS = 400L
	}

	private val handler = Handler(Looper.getMainLooper())
	private var dialog: Dialog? = null

	init {
		initializeWithIcon(R.drawable.ic_audio_delay)
	}

	override fun handleClickAction(
		playbackController: PlaybackController,
		videoPlayerAdapter: VideoPlayerAdapter,
		context: Context,
		view: View,
	) {
		videoPlayerAdapter.leanbackOverlayFragment.hideOverlay()
		dismissDialog()

		var delay = playbackController.audioDelay
		val apply = Runnable { playbackController.audioDelay = delay }

		val density = context.resources.displayMetrics.density
		fun dp(value: Int) = (value * density).toInt()
		val accent = ContextCompat.getColor(context, R.color.logo_gradient_stop)

		fun label(sizeSp: Float, color: Int, bold: Boolean = false) = TextView(context).apply {
			setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
			setTextColor(color)
			if (bold) typeface = Typeface.DEFAULT_BOLD
		}

		val statusView = label(15f, 0xB3FFFFFF.toInt())
		val valueView = label(28f, Color.WHITE, bold = true)
		val scale = AudioDelayScale(context, MAX_DELAY_MS, STEP_MS)

		val header = LinearLayout(context).apply {
			orientation = LinearLayout.HORIZONTAL
			gravity = Gravity.CENTER_VERTICAL
			addView(label(18f, Color.WHITE, bold = true).apply { setText(R.string.lbl_audio_delay) })
			addView(statusView, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
				marginStart = dp(16)
			})
			addView(label(14f, 0x80FFFFFF.toInt()).apply { setText(R.string.audio_delay_hint) })
			addView(valueView, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
				marginStart = dp(24)
			})
		}

		val content = LinearLayout(context).apply {
			orientation = LinearLayout.VERTICAL
			setPadding(dp(56), dp(16), dp(56), dp(12))
			setBackgroundColor(0xCC101014.toInt())
			addView(header)
			addView(scale, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
				topMargin = dp(8)
			})
		}

		fun render(animate: Boolean) {
			statusView.text = when {
				delay > 0 -> context.getString(R.string.audio_delay_value_later, delay)
				delay < 0 -> context.getString(R.string.audio_delay_value_earlier, -delay)
				else -> context.getString(R.string.audio_delay_value_none)
			}
			valueView.text = when {
				delay > 0 -> "+$delay ms"
				delay < 0 -> "−${-delay} ms"
				else -> "0 ms"
			}
			valueView.setTextColor(if (delay == 0) Color.WHITE else accent)
			scale.setValue(delay, animate)
		}
		render(animate = false)

		fun change(stepMs: Int) {
			delay = (delay + stepMs).coerceIn(-MAX_DELAY_MS, MAX_DELAY_MS)
			render(animate = true)
			handler.removeCallbacks(apply)
			handler.postDelayed(apply, APPLY_DEBOUNCE_MS)
		}

		dialog = Dialog(context).apply {
			requestWindowFeature(Window.FEATURE_NO_TITLE)
			setContentView(content)
			window?.apply {
				setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
				setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT)
				setDimAmount(0f)
				setGravity(Gravity.BOTTOM)
			}

			setOnKeyListener { dialog, keyCode, event ->
				if (event.action != KeyEvent.ACTION_DOWN) return@setOnKeyListener false
				when (keyCode) {
					KeyEvent.KEYCODE_DPAD_LEFT -> change(-STEP_MS)
					KeyEvent.KEYCODE_DPAD_RIGHT -> change(STEP_MS)
					KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> dialog.dismiss()
					else -> return@setOnKeyListener false
				}
				true
			}

			setOnDismissListener {
				if (playbackController.audioDelay != delay) {
					handler.removeCallbacks(apply)
					apply.run()
				}
				dialog = null
			}

			show()
		}
	}

	fun dismissDialog() {
		dialog?.dismiss()
	}
}
