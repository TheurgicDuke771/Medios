package com.amigos.android.medios;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import androidx.annotation.NonNull;
import androidx.media3.common.C;
import androidx.media3.extractor.DefaultExtractorInput;
import androidx.media3.extractor.DiscardingTrackOutput;
import androidx.media3.extractor.Extractor;
import androidx.media3.extractor.ExtractorInput;
import androidx.media3.extractor.ExtractorOutput;
import androidx.media3.extractor.PositionHolder;
import androidx.media3.extractor.SeekMap;
import androidx.media3.extractor.TrackOutput;

import org.junit.Test;

import java.io.EOFException;
import java.io.IOException;

public class RealLengthExtractorTest {
    private static final long SECOND = C.MICROS_PER_SECOND;
    private static final long LAST_SAMPLE = 10_000;
    private static final ExtractorInput FILE = fileOf(1000);

    @Test
    public void keepsLengthOfCompleteSong() throws IOException {
        assertEquals(120 * SECOND, readToEnd(song(120 * SECOND, 119_500_000), 0));
    }

    @Test
    public void correctsLengthOfCutOffSong() throws IOException {
        assertEquals(12 * SECOND + LAST_SAMPLE, readToEnd(song(120 * SECOND, 12 * SECOND), 0));
    }

    @Test
    public void correctsLengthThatIsTooShort() throws IOException {
        assertEquals(60 * SECOND + LAST_SAMPLE, readToEnd(song(16 * SECOND, 60 * SECOND), 0));
    }

    @Test
    public void correctsLengthIfFileEndsWithinSample() throws IOException {
        FakeExtractor song = song(120 * SECOND, 12 * SECOND);
        song.endsWithinSample = true;
        assertEquals(12 * SECOND + LAST_SAMPLE, readToEnd(song, 0));
    }

    @Test
    public void dropsIncompletePieceAtTheEnd() throws IOException {
        FakeExtractor song = song(120 * SECOND, 12 * SECOND);
        FakeOutput output = new FakeOutput();
        RealLengthExtractor extractor = new RealLengthExtractor(song);
        extractor.init(output);
        extractor.seek(0, 0);
        extractor.read(FILE, null);
        song.lastSampleUs = 13 * SECOND;
        extractor.read(fileOf(0), null);
        assertEquals(12 * SECOND + LAST_SAMPLE, output.lengthUs);
    }

    @Test
    public void keepsUnknownLength() throws IOException {
        assertEquals(C.TIME_UNSET, readToEnd(song(C.TIME_UNSET, SECOND), 0));
    }

    @Test
    public void reportsFileWithoutAnySound() {
        FakeExtractor song = song(120 * SECOND, C.TIME_UNSET);
        song.endsWithinSample = true;
        assertThrows(EOFException.class, () -> readToEnd(song, 0));
    }

    @Test
    public void endsAfterJumpToMissingPart() throws IOException {
        FakeExtractor song = song(120 * SECOND, 12 * SECOND);
        FakeOutput output = new FakeOutput();
        RealLengthExtractor extractor = new RealLengthExtractor(song);
        extractor.init(output);
        extractor.seek(0, 0);
        extractor.read(FILE, null);
        song.lastSampleUs = C.TIME_UNSET;
        extractor.seek(0, 60 * SECOND);
        assertEquals(Extractor.RESULT_END_OF_INPUT, extractor.read(FILE, null));
        assertEquals(60 * SECOND + LAST_SAMPLE, output.lengthUs);
    }

    /** Returns the length that the player gets to know. */
    private static long readToEnd(Extractor song, long startUs) throws IOException {
        FakeOutput output = new FakeOutput();
        RealLengthExtractor extractor = new RealLengthExtractor(song);
        extractor.init(output);
        extractor.seek(0, startUs);
        assertEquals(Extractor.RESULT_END_OF_INPUT, extractor.read(FILE, null));
        return output.lengthUs;
    }

    private static ExtractorInput fileOf(int bytesLeft) {
        return new DefaultExtractorInput((buffer, offset, length) -> C.RESULT_END_OF_INPUT,
                0, bytesLeft);
    }

    private static FakeExtractor song(long claimedLengthUs, long lastSampleUs) {
        return new FakeExtractor(claimedLengthUs, lastSampleUs);
    }

    private static class FakeExtractor implements Extractor {
        private final long claimedLengthUs;
        private long lastSampleUs;
        private ExtractorOutput output;
        private boolean hasSeekMap;
        boolean endsWithinSample;

        FakeExtractor(long claimedLengthUs, long lastSampleUs) {
            this.claimedLengthUs = claimedLengthUs;
            this.lastSampleUs = lastSampleUs;
        }

        @Override
        public boolean sniff(@NonNull ExtractorInput input) {
            return true;
        }

        @Override
        public void init(@NonNull ExtractorOutput output) {
            this.output = output;
        }

        @Override
        public int read(ExtractorInput input, PositionHolder seekPosition) throws IOException {
            if (!hasSeekMap) {
                output.seekMap(new SeekMap.Unseekable(claimedLengthUs));
                hasSeekMap = true;
            }
            if (lastSampleUs != C.TIME_UNSET) {
                output.track(0, C.TRACK_TYPE_AUDIO)
                        .sampleMetadata(lastSampleUs, C.BUFFER_FLAG_KEY_FRAME, 1, 0, null);
            }
            if (endsWithinSample) {
                throw new EOFException();
            }
            return RESULT_END_OF_INPUT;
        }

        @Override
        public void seek(long position, long timeUs) {
        }

        @Override
        public void release() {
        }
    }

    private static class FakeOutput implements ExtractorOutput {
        long lengthUs;

        @NonNull
        @Override
        public TrackOutput track(int id, int type) {
            return new DiscardingTrackOutput();
        }

        @Override
        public void endTracks() {
        }

        @Override
        public void seekMap(@NonNull SeekMap seekMap) {
            lengthUs = seekMap.getDurationUs();
        }
    }
}
