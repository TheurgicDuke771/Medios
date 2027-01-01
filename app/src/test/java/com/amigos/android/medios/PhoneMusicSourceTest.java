package com.amigos.android.medios;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.io.File;

public class PhoneMusicSourceTest {
    @Test
    public void readsTrackNumber() {
        assertEquals("2", PhoneMusicSource.getTrack("2"));
        assertEquals("2", PhoneMusicSource.getTrack("2/12"));
        assertEquals("2", PhoneMusicSource.getTrack("02"));
        assertEquals("1002", PhoneMusicSource.getTrack("1002"));
    }

    @Test
    public void ignoresOddTrackNumbers() {
        for (String track : new String[] {null, "", "0", "0/12", "-3", "A1", "/12", "99999999999"}) {
            assertNull(track, PhoneMusicSource.getTrack(track));
        }
    }

    @Test
    public void usesFileNameIfTitleIsBlank() {
        File file = new File("/Music/Mr. Song.mp3");
        assertEquals("Title", PhoneMusicSource.getTitle("Title", file));
        assertEquals("Mr. Song", PhoneMusicSource.getTitle("  ", file));
        assertEquals("Mr. Song", PhoneMusicSource.getTitle(null, file));
    }

    @Test
    public void ignoresBlankAndUnknownNames() {
        assertEquals("Queen", PhoneMusicSource.getName("Queen"));
        for (String name : new String[] {null, "", "  ", "<unknown>"}) {
            assertNull(name, PhoneMusicSource.getName(name));
        }
    }
}
