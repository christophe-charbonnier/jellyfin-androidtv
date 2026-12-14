package org.jellyfin.androidtv.util

import org.jellyfin.androidtv.BuildConfig

val appVersionCaption: String
	get() = buildString {
		append(BuildConfig.ARTIFACT_NAME, " ", BuildConfig.VERSION_NAME, " ", BuildConfig.BUILD_TYPE)
		if (BuildConfig.BUILD_TIME.isNotEmpty()) append(" · ", BuildConfig.BUILD_TIME)
	}
