package com.metrolist.shared.playback.sponsorblock

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Segments fetched for the currently playing video, shared with the player UI
 * so the seek bar can mark them. Published by every SponsorBlock fetch (the
 * Android/desktop skipping observers and the desktop player sampler) and
 * cleared whenever the song changes or fetching is disabled.
 */
object SponsorBlockSegments {
    private val _current = MutableStateFlow<Pair<String?, List<SponsorBlockSegment>>>(null to emptyList())
    val current: StateFlow<Pair<String?, List<SponsorBlockSegment>>> = _current.asStateFlow()

    fun publish(
        videoId: String?,
        segments: List<SponsorBlockSegment>,
    ) {
        _current.value = videoId to segments
    }

    fun clear() {
        _current.value = null to emptyList()
    }
}
