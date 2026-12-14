package org.jellyfin.androidtv.ui.playback.overlay

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.BaseAdapter
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import androidx.core.content.ContextCompat
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.playback.PlaybackController
import org.jellyfin.androidtv.util.TimeUtils
import org.jellyfin.sdk.model.api.ChapterInfo

/**
 * Translucent chapter list on the left side of the screen. Selecting a chapter seeks to it while keeping the panel
 * open; the panel is closed with back.
 */
class ChapterPanel(
	private val context: Context,
	private val playbackController: PlaybackController,
	private val chapters: List<ChapterInfo>,
) {
	companion object {
		private const val TICKS_PER_MS = 10_000
		private const val REFRESH_INTERVAL_MS = 1_000L
	}

	private val density = context.resources.displayMetrics.density
	private val accent = ContextCompat.getColor(context, R.color.logo_gradient_stop)
	private val handler = Handler(Looper.getMainLooper())
	private var currentIndex = -1
	private var dialog: Dialog? = null

	private val adapter = object : BaseAdapter() {
		override fun getCount() = chapters.size
		override fun getItem(position: Int) = chapters[position]
		override fun getItemId(position: Int) = position.toLong()

		override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
			val row = convertView as? ChapterRow ?: ChapterRow()
			row.bind(position, chapters[position], position == currentIndex)
			return row
		}
	}

	private val refresh = object : Runnable {
		override fun run() {
			updateCurrentChapter()
			handler.postDelayed(this, REFRESH_INTERVAL_MS)
		}
	}

	private fun dp(value: Number) = (value.toFloat() * density).toInt()

	private fun findCurrentIndex(): Int {
		val positionTicks = playbackController.currentPosition * TICKS_PER_MS
		return chapters.indexOfLast { it.startPositionTicks <= positionTicks }.coerceAtLeast(0)
	}

	private fun updateCurrentChapter() {
		val index = findCurrentIndex()
		if (index == currentIndex) return
		currentIndex = index
		adapter.notifyDataSetChanged()
	}

	fun show() {
		currentIndex = findCurrentIndex()

		val title = TextView(context).apply {
			setText(R.string.chapters)
			setTextColor(Color.WHITE)
			setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
			typeface = Typeface.DEFAULT_BOLD
			setPadding(dp(24), dp(32), dp(24), dp(12))
		}

		val list = ListView(context).apply {
			adapter = this@ChapterPanel.adapter
			divider = null
			selector = ColorDrawable(Color.TRANSPARENT)
			itemsCanFocus = false
			isVerticalScrollBarEnabled = false
			setPadding(dp(12), 0, dp(12), dp(24))
			clipToPadding = false
			setOnItemClickListener { _, _, position, _ ->
				playbackController.seek(chapters[position].startPositionTicks / TICKS_PER_MS)
				currentIndex = position
				this@ChapterPanel.adapter.notifyDataSetChanged()
			}
		}

		val content = LinearLayout(context).apply {
			orientation = LinearLayout.VERTICAL
			setBackgroundColor(0xCC101014.toInt())
			addView(title)
			addView(list, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
		}

		dialog = Dialog(context).apply {
			requestWindowFeature(Window.FEATURE_NO_TITLE)
			setContentView(content)
			window?.apply {
				setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
				setLayout(dp(320), WindowManager.LayoutParams.MATCH_PARENT)
				setGravity(Gravity.START or Gravity.FILL_VERTICAL)
				setDimAmount(0f)
			}
			setOnDismissListener {
				handler.removeCallbacks(refresh)
				dialog = null
			}
			show()
		}

		list.setSelection(currentIndex)
		list.post { list.requestFocus() }
		handler.postDelayed(refresh, REFRESH_INTERVAL_MS)
	}

	fun dismiss() {
		dialog?.dismiss()
	}

	private inner class ChapterRow : LinearLayout(context) {
		private val marker = View(context)
		private val name = TextView(context).apply {
			setTextColor(Color.WHITE)
			setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
			maxLines = 2
		}
		private val start = TextView(context).apply {
			setTextColor(0xB3FFFFFF.toInt())
			setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
		}

		init {
			orientation = HORIZONTAL
			gravity = Gravity.CENTER_VERTICAL
			minimumHeight = dp(56)
			setPadding(dp(12), dp(8), dp(16), dp(8))
			background = StateListDrawable().apply {
				val focused = GradientDrawable().apply {
					setColor(0x40FFFFFF)
					cornerRadius = dp(8).toFloat()
				}
				addState(intArrayOf(android.R.attr.state_selected), focused)
				addState(intArrayOf(android.R.attr.state_focused), focused)
				addState(intArrayOf(android.R.attr.state_pressed), focused)
			}

			val texts = LinearLayout(context).apply {
				orientation = VERTICAL
				addView(name)
				addView(start)
			}
			addView(marker, LayoutParams(dp(4), dp(36)).apply { marginEnd = dp(14) })
			addView(texts, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
		}

		fun bind(position: Int, chapter: ChapterInfo, current: Boolean) {
			name.text = chapter.name?.takeIf { it.isNotBlank() } ?: "#${position + 1}"
			name.typeface = if (current) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
			start.text = TimeUtils.formatMillis(chapter.startPositionTicks / TICKS_PER_MS)
			marker.background = GradientDrawable().apply {
				setColor(if (current) accent else Color.TRANSPARENT)
				cornerRadius = dp(2).toFloat()
			}
		}
	}
}
