package org.jellyfin.androidtv.ui.playback.overlay.action

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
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
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.playback.PlaybackController
import org.jellyfin.androidtv.ui.playback.overlay.CustomPlaybackTransportControlGlue
import org.jellyfin.androidtv.ui.playback.overlay.VideoPlayerAdapter

class AudioDelayAction(
	context: Context,
	customPlaybackTransportControlGlue: CustomPlaybackTransportControlGlue,
) : CustomAction(context, customPlaybackTransportControlGlue) {
	companion object {
		private const val MAX_DELAY_MS = 2000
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
		videoPlayerAdapter.leanbackOverlayFragment.setFading(false)
		dismissDialog()

		var delay = playbackController.audioDelay
		val apply = Runnable { playbackController.audioDelay = delay }

		val density = context.resources.displayMetrics.density
		val valueView = TextView(context).apply {
			gravity = Gravity.CENTER
			setTextColor(Color.WHITE)
			setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f)
		}
		val hintView = TextView(context).apply {
			gravity = Gravity.CENTER
			setTextColor(Color.LTGRAY)
			setText(R.string.audio_delay_hint)
		}
		val content = LinearLayout(context).apply {
			orientation = LinearLayout.VERTICAL
			setPadding((32 * density).toInt(), (12 * density).toInt(), (32 * density).toInt(), (12 * density).toInt())
			background = GradientDrawable().apply {
				setColor(0xB3202020.toInt())
				cornerRadius = 12 * density
			}
			addView(valueView)
			addView(hintView)
		}

		fun render() {
			valueView.text = when {
				delay > 0 -> context.getString(R.string.audio_delay_value_later, delay)
				delay < 0 -> context.getString(R.string.audio_delay_value_earlier, -delay)
				else -> context.getString(R.string.audio_delay_value_none)
			}
		}
		render()

		fun change(stepMs: Int) {
			delay = (delay + stepMs).coerceIn(-MAX_DELAY_MS, MAX_DELAY_MS)
			render()
			handler.removeCallbacks(apply)
			handler.postDelayed(apply, APPLY_DEBOUNCE_MS)
		}

		dialog = Dialog(context).apply {
			requestWindowFeature(Window.FEATURE_NO_TITLE)
			setContentView(content)
			window?.apply {
				setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
				setLayout(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT)
				setDimAmount(0f)
				// Keep the popup away from the transport controls and subtitles at the bottom
				setGravity(Gravity.TOP or Gravity.CENTER_HORIZONTAL)
				attributes = attributes.apply { y = (24 * density).toInt() }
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
				videoPlayerAdapter.leanbackOverlayFragment.setFading(true)
				dialog = null
			}

			show()
		}
	}

	fun dismissDialog() {
		dialog?.dismiss()
	}
}
