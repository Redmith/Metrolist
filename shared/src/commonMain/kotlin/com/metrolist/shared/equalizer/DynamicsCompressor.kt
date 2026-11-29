/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.equalizer

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Feed-forward dynamics compressor with a linked peak envelope follower, so
 * one gain applies to every channel of a frame and the stereo image is kept.
 * Attack and release are fixed at 10 ms and 100 ms; makeup gain is derived
 * from the threshold and ratio, so 0 dBFS in stays 0 dBFS out. Use one
 * instance per audio pipeline because the envelope state is not thread-safe.
 */
class DynamicsCompressor(
    private val sampleRate: Int,
    private val channelCount: Int,
) {
    private val attackAlpha = 1.0 - exp(-1.0 / (sampleRate * ATTACK_SECONDS))
    private val releaseAlpha = 1.0 - exp(-1.0 / (sampleRate * RELEASE_SECONDS))

    private var enabled = false
    private var thresholdDb = DEFAULT_THRESHOLD_DB
    private var ratio = DEFAULT_RATIO
    private var makeupGain = 1.0
    private var envelope = 0.0
    var gainReductionDb = 0.0
        private set

    init {
        require(sampleRate > 0 && channelCount > 0)
    }

    fun update(
        enabled: Boolean,
        thresholdDb: Double,
        ratio: Double,
    ) {
        this.enabled = enabled
        this.thresholdDb = thresholdDb.coerceIn(MIN_THRESHOLD_DB, MAX_THRESHOLD_DB)
        this.ratio = ratio.coerceIn(MIN_RATIO, MAX_RATIO)
        // Automatic makeup: the gain reduction a full-scale signal would get.
        val makeupDb =
            if (this.ratio > 1.0 && this.thresholdDb < 0.0) {
                (-this.thresholdDb * (1.0 - 1.0 / this.ratio)).coerceIn(0.0, MAX_MAKEUP_DB)
            } else {
                0.0
            }
        makeupGain = 10.0.pow(makeupDb / 20.0)
    }

    fun processPcm16(
        samples: ShortArray,
        count: Int = samples.size,
    ) {
        if (!enabled || ratio <= 1.0 || count <= 0) return
        var lastReductionDb = 0.0
        var i = 0
        while (i < count) {
            val frameEnd = minOf(i + channelCount, count)
            var peak = 0.0
            for (j in i until frameEnd) peak = maxOf(peak, abs(samples[j] / 32768.0))
            val alpha = if (peak > envelope) attackAlpha else releaseAlpha
            envelope += (peak - envelope) * alpha
            val gain = gainFor(envelope) * makeupGain
            lastReductionDb = -20.0 * log10(gain / makeupGain)
            for (j in i until frameEnd) {
                val y = samples[j] / 32768.0 * gain
                samples[j] = (y * 32768.0).coerceIn(-32768.0, 32767.0).roundToInt().toShort()
            }
            i = frameEnd
        }
        gainReductionDb = lastReductionDb
    }

    private fun gainFor(envelope: Double): Double {
        if (envelope <= 0.0) return 1.0
        val envelopeDb = 20.0 * log10(envelope)
        if (envelopeDb <= thresholdDb) return 1.0
        val reductionDb = (thresholdDb - envelopeDb) * (1.0 - 1.0 / ratio)
        return 10.0.pow(reductionDb / 20.0)
    }

    fun reset() {
        envelope = 0.0
        gainReductionDb = 0.0
    }

    companion object {
        const val ATTACK_SECONDS = 0.010
        const val RELEASE_SECONDS = 0.100
        const val MIN_THRESHOLD_DB = -60.0
        const val MAX_THRESHOLD_DB = 0.0
        const val DEFAULT_THRESHOLD_DB = -24.0
        const val MIN_RATIO = 1.0
        const val MAX_RATIO = 20.0
        const val DEFAULT_RATIO = 4.0
        const val MAX_MAKEUP_DB = 18.0
    }
}
