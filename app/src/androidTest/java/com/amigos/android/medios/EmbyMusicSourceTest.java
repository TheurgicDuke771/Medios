package com.amigos.android.medios;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.net.Uri;

import androidx.media3.common.C;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class EmbyMusicSourceTest {
    private static final Uri SONG = Uri.parse("emby://server/42");

    @Test
    public void convertsSongOnlyOnce() {
        Uri converted = EmbyMusicSource.toConverted(SONG, 200_000);
        assertEquals("emby://server/42/main.m3u8?length=200000", converted.toString());
        assertTrue(EmbyMusicSource.isConverted(converted));
        assertEquals(200_000, EmbyMusicSource.getLength(converted));
        assertTrue(EmbyMusicSource.canConvert(SONG));
        assertFalse(EmbyMusicSource.canConvert(converted));
    }

    @Test
    public void convertsSongOfUnknownLength() {
        Uri converted = EmbyMusicSource.toConverted(SONG, C.TIME_UNSET);
        assertEquals("emby://server/42/main.m3u8", converted.toString());
        assertEquals(0, EmbyMusicSource.getLength(converted));
    }

    @Test
    public void doesNotConvertSongsOnPhone() {
        assertFalse(EmbyMusicSource.canConvert(
                Uri.parse("content://media/external/audio/media/42")));
        assertFalse(EmbyMusicSource.canConvert(Uri.parse("file:///sdcard/Music/song.m4a")));
    }
}
