package com.amigos.android.medios;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.media3.common.PlaybackException;
import androidx.media3.exoplayer.upstream.Loader;

import org.junit.Test;

import java.io.EOFException;
import java.io.IOException;

public class BrokenSongSkipperTest {
    @Test
    public void skipsBrokenSongs() {
        assertTrue(isSongBroken(PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED, null));
        assertTrue(isSongBroken(PlaybackException.ERROR_CODE_DECODING_FAILED, null));
        assertTrue(isSongBroken(PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND, null));
        assertTrue(isSongBroken(PlaybackException.ERROR_CODE_IO_UNSPECIFIED, new EOFException()));
        assertTrue(isSongBroken(PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
                new Loader.UnexpectedLoaderException(new OutOfMemoryError())));
    }

    @Test
    public void stopsIfServerIsOutOfReach() {
        assertFalse(isSongBroken(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED, null));
        assertFalse(isSongBroken(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT, null));
        assertFalse(isSongBroken(PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
                new IOException("Not signed in")));
    }

    @Test
    public void stopsIfServerRefusesSignIn() {
        assertFalse(BrokenSongSkipper.isSongBroken(401));
        assertFalse(BrokenSongSkipper.isSongBroken(503));
        assertTrue(BrokenSongSkipper.isSongBroken(404));
        assertTrue(BrokenSongSkipper.isSongBroken(500));
    }

    @Test
    public void convertsOnlyIfFormatIsTheProblem() {
        assertTrue(BrokenSongSkipper.isFormatProblem(
                PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED));
        assertTrue(BrokenSongSkipper.isFormatProblem(
                PlaybackException.ERROR_CODE_DECODER_INIT_FAILED));
        assertFalse(BrokenSongSkipper.isFormatProblem(
                PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS));
        assertFalse(BrokenSongSkipper.isFormatProblem(
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED));
    }

    @Test
    public void convertedSongKeepsItsPlaceWhenShuffled() {
        assertArrayEquals(new int[] {4, 0, 1, 2, 3},
                BrokenSongSkipper.addToShuffleOrder(new int[] {3, 0, 1, 2}, 1));
        assertArrayEquals(new int[] {3, 4, 0, 2, 1},
                BrokenSongSkipper.addToShuffleOrder(new int[] {3, 0, 2, 1}, 3));
        assertArrayEquals(new int[] {0, 1},
                BrokenSongSkipper.addToShuffleOrder(new int[] {0}, 0));
    }

    private static boolean isSongBroken(int errorCode, Throwable cause) {
        return BrokenSongSkipper.isSongBroken(errorCode, cause);
    }
}
