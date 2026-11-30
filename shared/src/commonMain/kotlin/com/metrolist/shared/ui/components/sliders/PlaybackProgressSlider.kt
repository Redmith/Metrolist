/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components.sliders

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.metrolist.shared.playback.sponsorblock.SponsorBlockSegment
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.SliderStyle
import com.metrolist.shared.ui.LocalIsTv
import com.metrolist.shared.ui.playback.retainPlaybackKeyFocus

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PlaybackProgressSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    showThumb: Boolean = true,
    style: SliderStyle = Settings.shared.sliderStyle,
    colors: SliderColors = SliderDefaults.colors(),
    bufferedFraction: Float = 0f,
    animate: Boolean = true,
    trackThicknessDp: Float = Settings.shared.sliderTrackThicknessDp,
    valueProvider: () -> Float = { value },
    sponsorBlockSegments: List<SponsorBlockSegment> = emptyList(),
    sponsorBlockDurationMs: Long = 0L,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val segmentColor = MaterialTheme.colorScheme.error

    val latestValueProvider by rememberUpdatedState(valueProvider)
    val sliderState =
        rememberSliderState(
            value =
                value
                    .takeIf {
                        it.isFinite()
                    }?.coerceIn(0f, 1f) ?: 0f,
        )
    LaunchedEffect(sliderState) {
        snapshotFlow { latestValueProvider() }.collect { position ->
            sliderState.value = position.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
        }
    }
    LaunchedEffect(value) {
        sliderState.value = value.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
    }

    val focused by interactionSource.collectIsFocusedAsState()
    val isTv = LocalIsTv.current
    val focusColor = MaterialTheme.colorScheme.primary
    if (style == SliderStyle.DEFAULT_BUFFERED) {
        // The Default slider stays stock, so the buffered part only shows on this separate style.
        val bufferedTrack: @Composable (SliderState) -> Unit = {
            BufferedStockTrack(
                it,
                bufferedFraction,
                colors,
                enabled,
                sponsorBlockSegments,
                sponsorBlockDurationMs,
                segmentColor,
            )
        }
        val stockModifier =
            modifier
                .retainPlaybackKeyFocus()
                .fillMaxWidth()
                .then(if (isTv && focused) Modifier.border(3.dp, focusColor, RoundedCornerShape(8.dp)) else Modifier)
        if (!showThumb) {
            Slider(
                state = sliderState,
                modifier = stockModifier,
                enabled = enabled,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                colors = colors,
                interactionSource = interactionSource,
                thumb = { Spacer(Modifier.size(0.dp)) },
                track = bufferedTrack,
            )
        } else {
            Slider(
                state = sliderState,
                modifier = stockModifier,
                enabled = enabled,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                colors = colors,
                interactionSource = interactionSource,
                track = bufferedTrack,
            )
        }
        return
    }
    if (style == SliderStyle.DEFAULT) {
        // The stock track is wrapped only to overlay SponsorBlock segments; with
        // no segments the slider renders exactly as the stock Material 3 slider.
        val segmentTrack: @Composable (SliderState) -> Unit = {
            SponsorBlockStockTrack(it, sponsorBlockSegments, sponsorBlockDurationMs, colors, enabled, segmentColor)
        }
        if (!showThumb) {
            Slider(
                state = sliderState,
                modifier =
                    modifier
                        .retainPlaybackKeyFocus()
                        .fillMaxWidth()
                        .then(if (isTv && focused) Modifier.border(3.dp, focusColor, RoundedCornerShape(8.dp)) else Modifier),
                enabled = enabled,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                colors = colors,
                interactionSource = interactionSource,
                thumb = { Spacer(Modifier.size(0.dp)) },
                track = segmentTrack,
            )
        } else {
            Slider(
                state = sliderState,
                modifier =
                    modifier
                        .retainPlaybackKeyFocus()
                        .fillMaxWidth()
                        .then(if (isTv && focused) Modifier.border(3.dp, focusColor, RoundedCornerShape(8.dp)) else Modifier),
                enabled = enabled,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                colors = colors,
                interactionSource = interactionSource,
                track = segmentTrack,
            )
        }
        return
    }

    val trackThickness = trackThicknessDp.coerceIn(2f, 10f).dp
    val dragging by interactionSource.collectIsDraggedAsState()
    val activeColor = if (enabled) colors.activeTrackColor else colors.disabledActiveTrackColor
    val inactiveColor = activeColor.copy(alpha = activeColor.alpha * (77f / 255f))
    val motionScale = rememberCoroutineScope().coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
    val motionEnabled = animate && motionScale > 0f

    Slider(
        state = sliderState,
        modifier =
            modifier
                .retainPlaybackKeyFocus()
                .fillMaxWidth()
                .height(48.dp)
                .then(if (focused && !isTv) Modifier.border(1.dp, activeColor) else Modifier)
                .drawWithContent {
                    drawContent()
                    if (isTv && focused) {
                        val fraction = if (layoutDirection == LayoutDirection.Rtl) 1f - sliderState.value else sliderState.value
                        drawCircle(
                            color = focusColor,
                            radius = 12.dp.toPx(),
                            center = Offset(size.width * fraction, center.y),
                            style = Stroke(3.dp.toPx()),
                        )
                    }
                },
        enabled = enabled,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        colors = colors,
        interactionSource = interactionSource,
        thumb = { Spacer(Modifier.size(0.dp)) },
        track = { state ->
            when (style) {
                SliderStyle.SQUIGGLY -> {
                    SquigglyProgress(
                        progress = { state.value },
                        bufferedFraction = bufferedFraction,
                        color = activeColor,
                        isPlaying = isPlaying,
                        isDragging = dragging,
                        animate = motionEnabled,
                        thickness = trackThickness,
                        showThumb = showThumb,
                        segments = sponsorBlockSegments,
                        durationMs = sponsorBlockDurationMs,
                        segmentColor = segmentColor,
                    )
                }

                SliderStyle.WAVY, SliderStyle.LINEAR_WAVY -> {
                    // Ported from Metrolist's WavySlider: spring amplitude and 8dp round thumb.
                    val amplitude by animateFloatAsState(
                        targetValue = if (isPlaying) 1f else 0f,
                        animationSpec = if (animate) ProgressIndicatorDefaults.ProgressAnimationSpec else snap(),
                        label = "amplitude",
                    )
                    val stroke = with(LocalDensity.current) { Stroke(width = trackThickness.toPx(), cap = StrokeCap.Round) }
                    val thumbRadius = maxOf(8.dp, trackThickness)
                    val waveHeight =
                        WavyProgressIndicatorDefaults.LinearContainerHeight *
                            (trackThickness / MaterialWavyStrokeWidth)
                    Box(
                        Modifier.fillMaxWidth().height(maxOf(waveHeight, thumbRadius * 2)),
                        contentAlignment = Alignment.Center,
                    ) {
                        WavyProgress(
                            progress = { state.value },
                            bufferedFraction = bufferedFraction,
                            amplitude = amplitude,
                            color = activeColor,
                            trackColor = inactiveColor,
                            stroke = stroke,
                            gapSize = WavyProgressIndicatorDefaults.LinearIndicatorTrackGapSize + if (showThumb) thumbRadius else 0.dp,
                            moving = motionEnabled && isPlaying && !dragging,
                            thumbRadius = if (showThumb) thumbRadius else 0.dp,
                            modifier = Modifier.fillMaxWidth(),
                            segments = sponsorBlockSegments,
                            durationMs = sponsorBlockDurationMs,
                            segmentColor = segmentColor,
                        )
                        if (showThumb) {
                            Canvas(Modifier.fillMaxWidth().height(thumbRadius * 2)) {
                                val fraction = if (layoutDirection == LayoutDirection.Rtl) 1f - state.value else state.value
                                drawCircle(
                                    color = if (enabled) colors.thumbColor else colors.disabledThumbColor,
                                    radius = thumbRadius.toPx(),
                                    center = Offset(size.width * fraction, center.y),
                                )
                            }
                        }
                    }
                }

                else -> {
                    Canvas(Modifier.fillMaxWidth().height(trackThickness)) {
                        val playedX = size.width * state.value
                        val bufferedX = size.width * (bufferedFraction.takeIf { it.isFinite() } ?: state.value).coerceIn(state.value, 1f)
                        val strokeWidth = trackThickness.toPx()
                        scale(scaleX = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f, scaleY = 1f) {
                            drawLine(inactiveColor, Offset(0f, center.y), Offset(size.width, center.y), strokeWidth, StrokeCap.Round)
                            if (bufferedX > playedX) {
                                drawLine(
                                    activeColor.copy(alpha = activeColor.alpha * 0.38f),
                                    Offset(0f, center.y),
                                    Offset(bufferedX, center.y),
                                    strokeWidth,
                                    StrokeCap.Round,
                                )
                            }
                            drawLine(activeColor, Offset(0f, center.y), Offset(playedX, center.y), strokeWidth, StrokeCap.Round)
                            drawSponsorBlockSegments(
                                sponsorBlockSegments,
                                sponsorBlockDurationMs,
                                segmentColor,
                                strokeWidth,
                            )
                        }
                    }
                }
            }
        },
    )
}

// Shades the buffered part of the stock track's inactive segment and leaves the rest of the stock slider unchanged.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BufferedStockTrack(
    state: SliderState,
    bufferedFraction: Float,
    colors: SliderColors,
    enabled: Boolean,
    segments: List<SponsorBlockSegment> = emptyList(),
    durationMs: Long = 0L,
    segmentColor: Color = Color.Transparent,
) {
    val activeColor = if (enabled) colors.activeTrackColor else colors.disabledActiveTrackColor
    SliderDefaults.Track(
        sliderState = state,
        modifier =
            Modifier.drawWithContent {
                drawContent()
                val played = state.value.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
                val buffered = bufferedFraction.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
                val start = size.width * played + StockThumbClearance.toPx()
                val end = size.width * buffered
                if (end <= start && segments.isEmpty()) return@drawWithContent
                val outline = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(size.height / 2f))) }
                scale(scaleX = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f, scaleY = 1f) {
                    clipPath(outline) {
                        if (end > start) {
                            drawRoundRect(
                                color = activeColor.copy(alpha = activeColor.alpha * 0.38f),
                                topLeft = Offset(start, 0f),
                                size = Size(end - start, size.height),
                                cornerRadius = CornerRadius(StockTrackInsideCorner.toPx()),
                            )
                        }
                        drawSponsorBlockSegmentStripes(segments, durationMs, segmentColor)
                    }
                }
            },
        enabled = enabled,
        colors = colors,
    )
}

// Stock track with SponsorBlock segments overlaid as stripes; the slider itself stays stock.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SponsorBlockStockTrack(
    state: SliderState,
    segments: List<SponsorBlockSegment>,
    durationMs: Long,
    colors: SliderColors,
    enabled: Boolean,
    segmentColor: Color,
) {
    SliderDefaults.Track(
        sliderState = state,
        modifier =
            Modifier.drawWithContent {
                drawContent()
                if (segments.isEmpty() || durationMs <= 0L) return@drawWithContent
                val outline = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(size.height / 2f))) }
                scale(scaleX = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f, scaleY = 1f) {
                    clipPath(outline) {
                        drawSponsorBlockSegmentStripes(segments, durationMs, segmentColor)
                    }
                }
            },
        enabled = enabled,
        colors = colors,
    )
}

// Draws each segment as a stripe spanning the track height. Caller clips to the track shape.
private fun DrawScope.drawSponsorBlockSegmentStripes(
    segments: List<SponsorBlockSegment>,
    durationMs: Long,
    color: Color,
) {
    if (segments.isEmpty() || durationMs <= 0L) return
    for (segment in segments) {
        val start = size.width * (segment.startMs.toFloat() / durationMs).coerceIn(0f, 1f)
        val end = size.width * (segment.endMs.toFloat() / durationMs).coerceIn(0f, 1f)
        if (end <= start) continue
        drawRoundRect(
            color = color,
            topLeft = Offset(start, 0f),
            size = Size(end - start, size.height),
            cornerRadius = CornerRadius(StockTrackInsideCorner.toPx()),
        )
    }
}

// Draws each segment as a line tramo over a custom track canvas.
private fun DrawScope.drawSponsorBlockSegments(
    segments: List<SponsorBlockSegment>,
    durationMs: Long,
    color: Color,
    strokeWidth: Float,
) {
    if (segments.isEmpty() || durationMs <= 0L) return
    for (segment in segments) {
        val startX = size.width * (segment.startMs.toFloat() / durationMs).coerceIn(0f, 1f)
        val endX = size.width * (segment.endMs.toFloat() / durationMs).coerceIn(0f, 1f)
        if (endX <= startX) continue
        drawLine(
            color,
            Offset(startX, center.y),
            Offset(endX, center.y),
            strokeWidth,
            StrokeCap.Round,
        )
    }
}

// The stock track keeps half of its 4 dp thumb plus a 6 dp gap clear on each side of the thumb.
private val StockThumbClearance = 8.dp
private val StockTrackInsideCorner = 2.dp
