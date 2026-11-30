package io.kinescope.sdk.player

import androidx.media3.common.C
import androidx.media3.common.DataReader
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.TrackOutput
import org.junit.Assert.assertEquals
import org.junit.Test

/** Live AAC samples flagged non-sync must still reach the sample queue (0.1.23). */
@UnstableApi
class KinescopeHlsExtractorFactoryTest {

    private class RecordingTrackOutput : TrackOutput {
        val flags = mutableListOf<Int>()
        override fun format(format: Format) = Unit
        override fun sampleData(input: DataReader, length: Int, allowEndOfInput: Boolean, sampleDataPart: Int) = length
        override fun sampleData(data: ParsableByteArray, length: Int, sampleDataPart: Int) = Unit
        override fun sampleMetadata(timeUs: Long, flags: Int, size: Int, offset: Int, cryptoData: TrackOutput.CryptoData?) {
            this.flags += flags
        }
    }

    @Test
    fun aacLc_nonSyncSample_becomesKeyFrame() {
        val recorder = RecordingTrackOutput()
        val output = KinescopeHlsExtractorFactory.AudioKeyframeTrackOutput(recorder)
        output.format(Format.Builder().setSampleMimeType(MimeTypes.AUDIO_AAC).setCodecs("mp4a.40.2").build())

        output.sampleMetadata(0L, 0, 100, 0, null)

        assertEquals(C.BUFFER_FLAG_KEY_FRAME, recorder.flags.single() and C.BUFFER_FLAG_KEY_FRAME)
    }

    @Test
    fun unknownCodec_flagsUnchanged() {
        val recorder = RecordingTrackOutput()
        val output = KinescopeHlsExtractorFactory.AudioKeyframeTrackOutput(recorder)
        output.format(Format.Builder().setSampleMimeType(MimeTypes.AUDIO_AAC).setCodecs(null).build())

        output.sampleMetadata(0L, 0, 100, 0, null)

        assertEquals(0, recorder.flags.single())
    }
}
