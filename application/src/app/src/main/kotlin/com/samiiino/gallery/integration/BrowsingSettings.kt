package com.samiiino.gallery.integration

import com.samiiino.gallery.domain.media.MediaKey
import com.samiiino.gallery.preferences.AppPreferences
import com.samiiino.gallery.preferences.AppToggle
import com.samiiino.gallery.preferences.LastViewedMediaState

internal fun AppPreferences.rootSwipesEnabled(selecting: Boolean, searchActive: Boolean): Boolean =
    !selecting && !searchActive && isOn(AppToggle.ROOT_SWIPE)

internal fun AppPreferences.lastViewedLabelKey(state: LastViewedMediaState): MediaKey? =
    if (isOn(AppToggle.LAST_VIEWED_LABEL)) (state as? LastViewedMediaState.Ready)?.key else null
