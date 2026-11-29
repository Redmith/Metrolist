package com.metrolist.android.ui.player

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import com.metrolist.android.playback.PlayerConnection
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import timber.log.Timber
import kotlin.math.pow
import kotlin.math.sqrt

// Fork-only: audio visualizers are a rejected feature upstream (see AGENTS.md).
// Do not propose this as a pull request.

private const val VISUALIZER_BAR_COUNT = 32
private const val VISUALIZER_SAMPLE_INTERVAL_MS = 50L

/**
 * FFT bars over the album artwork, driven by [android.media.audiofx.Visualizer]
 * on the current audio session. Silent when the session is unavailable, the
 * permission is denied, or the device does not support Visualizer.
 */
@Composable
internal fun AudioVisualizerBars(
    playerConnection: PlayerConnection,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var permissionGranted by remember { mutableStateOf(hasRecordAudioPermission(context)) }
    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            permissionGranted = granted
        }
    LaunchedEffect(Unit) {
        if (!permissionGranted) permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }
    if (!permissionGranted) return

    val isPlaying by playerConnection.isPlaying.collectAsState()
    val currentSong by playerConnection.currentSong.collectAsState()
    var audioSessionId by remember { mutableIntStateOf(playerConnection.audioSessionId) }
    val videoPlayer = playerConnection.videoPlayer
    // Crossfades and preloads create new players, so re-create the Visualizer
    // whenever the session changes, like SystemAudioEffects does.
    DisposableEffect(videoPlayer, currentSong?.id) {
        val listener =
            object : Player.Listener {
                override fun onAudioSessionIdChanged(sessionId: Int) {
                    audioSessionId = sessionId.coerceAtLeast(0)
                }
            }
        videoPlayer?.addListener(listener)
        audioSessionId = playerConnection.audioSessionId
        onDispose { videoPlayer?.removeListener(listener) }
    }
    val visualizer =
        remember(audioSessionId) {
            if (audioSessionId <= 0) {
                null
            } else {
                runCatching {
                    Visualizer(audioSessionId).apply {
                        captureSize = Visualizer.getCaptureSizeRange()[1]
                        enabled = true
                    }
                }.onFailure {
                    Timber.tag("AudioVisualizer").w(it, "Visualizer unavailable for session $audioSessionId")
                }.getOrNull()
            }
        }
    DisposableEffect(visualizer) {
        onDispose { runCatching { visualizer?.release() } }
    }
    var bars by remember { mutableStateOf(FloatArray(VISUALIZER_BAR_COUNT)) }
    LaunchedEffect(visualizer, isPlaying) {
        if (visualizer == null) return@LaunchedEffect
        val fft = ByteArray(visualizer.captureSize)
        while (isActive) {
            if (isPlaying && visualizer.getFft(fft) == Visualizer.SUCCESS) {
                bars = fftBars(fft, VISUALIZER_BAR_COUNT)
            } else {
                bars = FloatArray(VISUALIZER_BAR_COUNT)
            }
            delay(VISUALIZER_SAMPLE_INTERVAL_MS)
        }
    }
    if (visualizer == null) return
    Canvas(modifier) {
        val gap = size.width / (VISUALIZER_BAR_COUNT * 2f)
        val barWidth = gap
        val minHeight = 2.dp.toPx()
        for (i in bars.indices) {
            val barHeight = (size.height * 0.6f * bars[i]).coerceAtLeast(minHeight)
            val x = i * (barWidth + gap)
            drawRoundRect(
                color = Color.White.copy(alpha = 0.8f),
                topLeft = Offset(x, size.height - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f),
            )
        }
    }
}

private fun hasRecordAudioPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

/** Log-spaced FFT magnitudes, one per bar, normalized to 0..1. */
private fun fftBars(
    fft: ByteArray,
    barCount: Int,
): FloatArray {
    val bars = FloatArray(barCount)
    val binCount = fft.size / 2
    if (binCount <= 0) return bars
    for (i in 0 until barCount) {
        val start = ((binCount - 1) * (i.toDouble() / barCount).pow(2.0)).toInt().coerceIn(0, binCount - 1)
        val end = ((binCount - 1) * ((i + 1).toDouble() / barCount).pow(2.0)).toInt().coerceIn(start + 1, binCount)
        var peak = 0
        for (bin in start until end) peak = maxOf(peak, fft[bin].toInt() and 0xFF)
        bars[i] = sqrt((peak / 128f).coerceIn(0f, 1f))
    }
    return bars
}
