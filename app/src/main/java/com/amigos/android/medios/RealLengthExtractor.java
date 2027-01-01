package com.amigos.android.medios;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.OptIn;
import androidx.media3.common.C;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.extractor.Extractor;
import androidx.media3.extractor.ExtractorInput;
import androidx.media3.extractor.ExtractorOutput;
import androidx.media3.extractor.ExtractorsFactory;
import androidx.media3.extractor.ForwardingExtractor;
import androidx.media3.extractor.ForwardingExtractorOutput;
import androidx.media3.extractor.ForwardingSeekMap;
import androidx.media3.extractor.ForwardingTrackOutput;
import androidx.media3.extractor.PositionHolder;
import androidx.media3.extractor.SeekMap;
import androidx.media3.extractor.TrackOutput;

import java.io.EOFException;
import java.io.IOException;

/**
 * Corrects the length of songs once their real end is known. Incomplete downloads still claim to
 * have the full length, and the player would be silent for the rest of it. Some MP3 files don't
 * tell their length, and the guess may be far too long or too short.
 */
@OptIn(markerClass = UnstableApi.class)
class RealLengthExtractor extends ForwardingExtractor {
    /** Lengths are not exact, so a small difference is fine. */
    private static final long TOLERANCE_US = C.MICROS_PER_SECOND;
    /** The last piece of a song takes about this long. */
    private static final long LAST_SAMPLE_US = 10_000;

    private ExtractorOutput output;
    @Nullable
    private SeekMap claimed;
    private boolean hasSamples;
    private boolean isAtEndOfFile;
    private long readUntilUs;

    RealLengthExtractor(Extractor extractor) {
        super(extractor);
    }

    /** Wraps each of the factory's extractors, which read the different types of files. */
    static ExtractorsFactory addTo(ExtractorsFactory factory) {
        return () -> {
            Extractor[] extractors = factory.createExtractors();
            for (int i = 0; i < extractors.length; i++) {
                extractors[i] = new RealLengthExtractor(extractors[i]);
            }
            return extractors;
        };
    }

    @Override
    public void init(@NonNull ExtractorOutput output) {
        this.output = output;
        super.init(new ForwardingExtractorOutput(output) {
            @NonNull
            @Override
            public TrackOutput track(int id, int type) {
                return new ForwardingTrackOutput(super.track(id, type)) {
                    @Override
                    public void sampleMetadata(long timeUs, int flags, int size, int offset,
                            @Nullable CryptoData cryptoData) {
                        hasSamples = true;
                        if (isAtEndOfFile && endsEarly(timeUs)) {
                            // May be incomplete, which some decoders can't handle
                            return;
                        }
                        readUntilUs = Math.max(readUntilUs, timeUs);
                        super.sampleMetadata(timeUs, flags, size, offset, cryptoData);
                    }
                };
            }

            @Override
            public void seekMap(@NonNull SeekMap seekMap) {
                claimed = seekMap;
                super.seekMap(seekMap);
            }
        });
    }

    @Override
    public int read(@NonNull ExtractorInput input, @NonNull PositionHolder seekPosition)
            throws IOException {
        isAtEndOfFile = input.getPosition() == input.getLength();
        int result;
        try {
            result = super.read(input, seekPosition);
        } catch (EOFException e) {
            if (!hasSamples) {
                throw e;
            }
            result = RESULT_END_OF_INPUT;
        }
        if (result == RESULT_END_OF_INPUT) {
            correctLength();
        }
        return result;
    }

    private void correctLength() {
        long lengthUs = readUntilUs + LAST_SAMPLE_US;
        if (!hasSamples || claimed == null || claimed.getDurationUs() == C.TIME_UNSET
                || Math.abs(lengthUs - claimed.getDurationUs()) <= TOLERANCE_US) {
            return;
        }
        output.seekMap(new ForwardingSeekMap(claimed) {
            @Override
            public long getDurationUs() {
                return lengthUs;
            }
        });
    }

    private boolean endsEarly(long endUs) {
        return claimed != null && claimed.getDurationUs() != C.TIME_UNSET
                && endUs < claimed.getDurationUs() - TOLERANCE_US;
    }

    @Override
    public void seek(long position, long timeUs) {
        readUntilUs = timeUs;
        super.seek(position, timeUs);
    }
}
