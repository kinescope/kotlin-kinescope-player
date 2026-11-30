package io.kinescope.sdk.player

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.DataReader
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.common.util.TimestampAdjuster
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.analytics.PlayerId
import androidx.media3.exoplayer.hls.DefaultHlsExtractorFactory
import androidx.media3.exoplayer.hls.HlsExtractorFactory
import androidx.media3.exoplayer.hls.HlsMediaChunkExtractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.TrackOutput
import androidx.media3.extractor.text.SubtitleParser

/**
 * HLS extractors that mark audio samples as key frames when every sample of the codec is a sync
 * sample (AAC LC, MP3, AC-3…).
 *
 * Kinescope live fMP4 flags every AAC sample as `sample_is_non_sync_sample`. Media3 drops samples
 * until the first key frame *before* it applies its "all AAC samples are sync samples" override,
 * so no audio sample is ever queued: the audio decoder gets no input and playback stays in
 * buffering with the first video frame on screen. Browsers ignore the flag, so the web player plays.
 */
@OptIn(UnstableApi::class)
internal class KinescopeHlsExtractorFactory(
    private val delegate: HlsExtractorFactory = DefaultHlsExtractorFactory(),
) : HlsExtractorFactory {

    override fun createExtractor(
        uri: Uri,
        format: Format,
        muxedCaptionFormats: MutableList<Format>?,
        timestampAdjuster: TimestampAdjuster,
        responseHeaders: MutableMap<String, MutableList<String>>,
        sniffingExtractorInput: ExtractorInput,
        playerId: PlayerId,
    ): HlsMediaChunkExtractor = AudioKeyframeChunkExtractor(
        delegate.createExtractor(
            uri,
            format,
            muxedCaptionFormats,
            timestampAdjuster,
            responseHeaders,
            sniffingExtractorInput,
            playerId,
        ),
    )

    override fun setSubtitleParserFactory(subtitleParserFactory: SubtitleParser.Factory): HlsExtractorFactory {
        delegate.setSubtitleParserFactory(subtitleParserFactory)
        return this
    }

    override fun experimentalParseSubtitlesDuringExtraction(
        parseSubtitlesDuringExtraction: Boolean,
    ): HlsExtractorFactory {
        delegate.experimentalParseSubtitlesDuringExtraction(parseSubtitlesDuringExtraction)
        return this
    }

    override fun experimentalSetCodecsToParseWithinGopSampleDependencies(
        codecsToParseWithinGopSampleDependencies: Int,
    ): HlsExtractorFactory {
        delegate.experimentalSetCodecsToParseWithinGopSampleDependencies(codecsToParseWithinGopSampleDependencies)
        return this
    }

    override fun getOutputTextFormat(sourceFormat: Format): Format =
        delegate.getOutputTextFormat(sourceFormat)

    private class AudioKeyframeChunkExtractor(
        private val delegate: HlsMediaChunkExtractor,
    ) : HlsMediaChunkExtractor {
        override fun init(extractorOutput: ExtractorOutput) =
            delegate.init(AudioKeyframeExtractorOutput(extractorOutput))

        override fun read(extractorInput: ExtractorInput): Boolean = delegate.read(extractorInput)

        override fun isPackedAudioExtractor(): Boolean = delegate.isPackedAudioExtractor()

        override fun isReusable(): Boolean = delegate.isReusable()

        override fun recreate(): HlsMediaChunkExtractor = AudioKeyframeChunkExtractor(delegate.recreate())

        override fun onTruncatedSegmentParsed() = delegate.onTruncatedSegmentParsed()
    }

    private class AudioKeyframeExtractorOutput(
        private val delegate: ExtractorOutput,
    ) : ExtractorOutput {
        override fun track(id: Int, type: Int): TrackOutput {
            val track = delegate.track(id, type)
            return if (type == C.TRACK_TYPE_AUDIO) AudioKeyframeTrackOutput(track) else track
        }

        override fun endTracks() = delegate.endTracks()

        override fun seekMap(seekMap: SeekMap) = delegate.seekMap(seekMap)
    }

    /** Sets [C.BUFFER_FLAG_KEY_FRAME] on audio samples of codecs where every sample is a sync sample. */
    internal class AudioKeyframeTrackOutput(
        private val delegate: TrackOutput,
    ) : TrackOutput {
        private var allSamplesAreSyncSamples = false

        override fun format(format: Format) {
            allSamplesAreSyncSamples =
                MimeTypes.allSamplesAreSyncSamples(format.sampleMimeType, format.codecs)
            delegate.format(format)
        }

        override fun durationUs(durationUs: Long) = delegate.durationUs(durationUs)

        override fun sampleData(
            input: DataReader,
            length: Int,
            allowEndOfInput: Boolean,
            sampleDataPart: Int,
        ): Int = delegate.sampleData(input, length, allowEndOfInput, sampleDataPart)

        override fun sampleData(data: ParsableByteArray, length: Int, sampleDataPart: Int) =
            delegate.sampleData(data, length, sampleDataPart)

        override fun sampleMetadata(
            timeUs: Long,
            flags: Int,
            size: Int,
            offset: Int,
            cryptoData: TrackOutput.CryptoData?,
        ) {
            val fixedFlags = if (allSamplesAreSyncSamples) flags or C.BUFFER_FLAG_KEY_FRAME else flags
            delegate.sampleMetadata(timeUs, fixedFlags, size, offset, cryptoData)
        }
    }
}
