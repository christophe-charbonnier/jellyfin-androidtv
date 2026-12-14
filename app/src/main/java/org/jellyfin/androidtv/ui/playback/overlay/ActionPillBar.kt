package org.jellyfin.androidtv.ui.playback.overlay

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.leanback.widget.Action
import org.jellyfin.androidtv.R

/**
 * Single row of labelled "pill" buttons shown below the seek bar, replacing the leanback icon-only control rows.
 */
class ActionPillBar(
	context: Context,
	private val onActionClicked: (action: Action, view: View) -> Unit,
) : LinearLayout(context) {
	private val density = context.resources.displayMetrics.density
	private val accent = ContextCompat.getColor(context, R.color.logo_gradient_stop)
	private val pills = mutableMapOf<Action, TextView>()

	init {
		orientation = HORIZONTAL
		clipChildren = false
		clipToPadding = false
	}

	private fun dp(value: Number) = (value.toFloat() * density).toInt()

	fun setActions(actions: List<Action>) {
		val focusedAction = pills.entries.firstOrNull { it.value.isFocused }?.key
		removeAllViews()
		pills.clear()

		for (action in actions) {
			val pill = createPill(action)
			pills[action] = pill
			addView(pill, LayoutParams(LayoutParams.WRAP_CONTENT, dp(44)).apply { marginEnd = dp(12) })
			bind(pill, action)
		}

		focusedAction?.let { pills[it] }?.requestFocus()
	}

	fun refresh(action: Action) {
		pills[action]?.let { bind(it, action) }
	}

	private fun createPill(action: Action) = TextView(context).apply {
		isFocusable = true
		isClickable = true
		gravity = Gravity.CENTER_VERTICAL
		setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
		setTextColor(Color.WHITE)
		setPadding(dp(16), 0, dp(20), 0)
		compoundDrawablePadding = dp(10)
		compoundDrawableTintList = ColorStateList.valueOf(Color.WHITE)
		background = StateListDrawable().apply {
			addState(intArrayOf(android.R.attr.state_focused), pillShape(accent))
			addState(intArrayOf(), pillShape(0x24FFFFFF))
		}
		setOnFocusChangeListener { _, hasFocus -> typeface = if (hasFocus) Typeface.DEFAULT_BOLD else Typeface.DEFAULT }
		setOnClickListener { onActionClicked(action, it) }
	}

	private fun pillShape(color: Int) = GradientDrawable().apply {
		setColor(color)
		cornerRadius = dp(22).toFloat()
	}

	private fun bind(pill: TextView, action: Action) {
		pill.text = action.label1
		val icon = action.icon?.constantState?.newDrawable(resources)?.mutate()
		icon?.setBounds(0, 0, dp(22), dp(22))
		pill.setCompoundDrawablesRelative(icon, null, null, null)
	}
}
