package org.jellyfin.androidtv.ui.playback

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink

/**
 * Renderers factory that allows shifting audio relative to video.
 *
 * When audio is playing, ExoPlayer uses the audio sink position as the master clock that video frames are synced to.
 * Offsetting the reported position moves the video (and subtitles) relative to the audio without touching the audio
 * samples, so it also works with passthrough audio.
 */
@OptIn(UnstableApi::class)
class AudioDelayRenderersFactory(context: Context) : DefaultRenderersFactory(context) {
	/**
	 * Audio delay in microseconds. Positive values delay the audio, negative values advance it.
	 */
	@Volatile
	var audioDelayUs: Long = 0

	override fun buildAudioSink(
		context: Context,
		enableFloatOutput: Boolean,
		enableAudioOutputPlaybackParams: Boolean,
	): AudioSink? {
		val sink = super.buildAudioSink(context, enableFloatOutput, enableAudioOutputPlaybackParams) ?: return null

		return object : ForwardingAudioSink(sink) {
			override fun getCurrentPositionUs(sourceEnded: Boolean): Long {
				val positionUs = super.getCurrentPositionUs(sourceEnded)
				if (positionUs == AudioSink.CURRENT_POSITION_NOT_SET) return positionUs
				return positionUs + audioDelayUs
			}
		}
	}
}
