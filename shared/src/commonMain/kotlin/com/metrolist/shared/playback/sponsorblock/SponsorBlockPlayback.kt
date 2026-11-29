package com.metrolist.shared.playback.sponsorblock

import com.metrolist.shared.model.SongItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

suspend fun observeSponsorBlockSkipping(
    currentSong: StateFlow<SongItem?>,
    currentPosition: StateFlow<Long>,
    duration: StateFlow<Long>,
    isPlaying: StateFlow<Boolean>,
    enabled: Flow<Boolean>,
    categories: Flow<Set<String>>,
    canSeek: () -> Boolean,
    seekTo: (Long) -> Unit,
    onSkipped: () -> Unit,
    client: SponsorBlockClient = SponsorBlockClient.shared,
) {
    combine(currentSong, enabled, categories) { song, active, activeCategories ->
        Triple(song, active, activeCategories)
    }
        .distinctUntilChanged()
        .collectLatest { (song, active, activeCategories) ->
            // Clear stale segments as soon as the song or the toggles change.
            SponsorBlockSegments.publish(song?.id, emptyList())
            if (!active || activeCategories.isEmpty()) return@collectLatest
            val segments = client.segments(song, active, activeCategories)
            SponsorBlockSegments.publish(song?.id, segments)
            if (segments.isEmpty()) return@collectLatest
            var pendingTarget: Long? = null
            combine(currentPosition, isPlaying) { position, playing -> position to playing }.collect { (position, playing) ->
                if (currentSong.value != song || !canSkipSponsorBlockSegments(currentSong.value, active)) return@collect
                val target = segments.skipTarget(position, duration.value)
                if (target == null) pendingTarget = null
                if (playing && canSeek() && target != null && target != pendingTarget) {
                    pendingTarget = target
                    seekTo(target)
                    onSkipped()
                }
            }
        }
}
