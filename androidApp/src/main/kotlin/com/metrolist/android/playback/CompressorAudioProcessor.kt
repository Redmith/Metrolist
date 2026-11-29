package com.metrolist.android.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.metrolist.shared.equalizer.DynamicsCompressor
import com.metrolist.shared.settings.Settings
import java.nio.ByteBuffer

/** Dynamics compressor. Bypasses non-16-bit PCM to avoid failing playback on unsupported formats. */
@OptIn(UnstableApi::class)
internal class CompressorAudioProcessor : BaseAudioProcessor() {
    private var compressor: DynamicsCompressor? = null
    private var samples = ShortArray(0)

    @Volatile var enabled = false
        private set

    @Volatile var thresholdDb = DynamicsCompressor.DEFAULT_THRESHOLD_DB.toFloat()
        private set

    @Volatile var ratio = DynamicsCompressor.DEFAULT_RATIO.toFloat()
        private set

    @Volatile private var gainReductionDb = 0f

    fun diagnosticDetails(): Map<String, String> =
        mapOf(
            "compressorEnabled" to enabled.toString(),
            "compressorGainReductionDb" to gainReductionDb.toString(),
        )

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) return AudioProcessor.AudioFormat.NOT_SET
        compressor = DynamicsCompressor(inputAudioFormat.sampleRate, inputAudioFormat.channelCount)
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val output = replaceOutputBuffer(size)
        // Settings are read per buffer so threshold, ratio and the toggle apply without rebuilding the player.
        enabled = Settings.shared.compressorEnabled
        thresholdDb = Settings.shared.compressorThresholdDb
        ratio = Settings.shared.compressorRatio
        val count = size / 2
        if (samples.size < count) samples = ShortArray(count)
        // Media3 PCM buffers use native byte order, which the short views inherit.
        inputBuffer.asShortBuffer().get(samples, 0, count)
        inputBuffer.position(inputBuffer.limit())
        val dsp = compressor
        if (dsp != null && enabled) {
            dsp.update(true, thresholdDb.toDouble(), ratio.toDouble())
            dsp.processPcm16(samples, count)
            gainReductionDb = dsp.gainReductionDb.toFloat()
        } else {
            gainReductionDb = 0f
        }
        output.asShortBuffer().put(samples, 0, count)
        output.position(count * 2)
        output.flip()
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        compressor?.reset()
    }

    override fun onReset() {
        compressor = null
        gainReductionDb = 0f
    }
}
