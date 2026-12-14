package org.jellyfin.androidtv.ui.playback.overlay.action

import android.content.Context
import android.view.View
import org.jellyfin.androidtv.R
import org.jellyfin.androidtv.ui.playback.PlaybackController
import org.jellyfin.androidtv.ui.playback.overlay.ChapterPanel
import org.jellyfin.androidtv.ui.playback.overlay.CustomPlaybackTransportControlGlue
import org.jellyfin.androidtv.ui.playback.overlay.VideoPlayerAdapter

class ChapterAction(
	context: Context,
	customPlaybackTransportControlGlue: CustomPlaybackTransportControlGlue,
) : CustomAction(context, customPlaybackTransportControlGlue) {
	private var panel: ChapterPanel? = null

	init {
		initializeWithIcon(R.drawable.ic_select_chapter)
	}

	override fun handleClickAction(
		playbackController: PlaybackController,
		videoPlayerAdapter: VideoPlayerAdapter,
		context: Context,
		view: View,
	) {
		val chapters = playbackController.currentlyPlayingItem?.chapters.orEmpty()
		if (chapters.isEmpty()) return

		videoPlayerAdapter.leanbackOverlayFragment.hideOverlay()
		dismissPanel()
		panel = ChapterPanel(context, playbackController, chapters).also { it.show() }
	}

	fun dismissPanel() {
		panel?.dismiss()
		panel = null
	}
}
