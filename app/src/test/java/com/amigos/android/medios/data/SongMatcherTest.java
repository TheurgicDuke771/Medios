package com.amigos.android.medios.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class SongMatcherTest {
    @Test
    public void ignoresSpelling() {
        assertSame("HALO ", "BEYONC\u00c9", "Halo", "Beyonce\u0301");
        assertSame("Don\u2019t Stop", "Quotes", "Don't stop", "quotes");
        assertSame("Mrs. Robinson", "Simon & Garfunkel", "Mrs Robinson", "Simon and Garfunkel");
    }

    @Test
    public void ignoresGuests() {
        assertSame("Crazy (feat. Jay-Z)", "Queen B", "Crazy", "Queen B, Jay-Z");
        assertSame("Crazy", "Queen B ft. Jay-Z", "Crazy [Featuring Jay-Z]", "Queen B; Jay-Z");
        assertSame("Thunder", "AC/DC", "Thunder", "AC/DC");
    }

    @Test
    public void keepsDifferentSongsApart() {
        assertDifferent("Song", "Artist", "Song 2", "Artist");
        assertDifferent("Song", "Artist", "Song", "Other artist");
        assertDifferent("Song", "Artist", "Song (live)", "Artist");
        assertDifferent("Defeat", "Artist", "De", "Artist");
        assertDifferent("Feat of Strength", "Artist", "Feathers", "Artist");
        assertDifferent("\u0995\u09be", "Artist", "\u0995\u09bf", "Artist");
    }

    @Test
    public void handlesOddNames() {
        assertNotNull(SongMatcher.getKey("\ud83c\udfb5", "\ud83e\udd84"));
        assertDifferent("?", "Artist", "!", "Artist");
        assertNotNull(SongMatcher.getKey("Song", "/"));
        assertNotNull(SongMatcher.getKey("feat. Someone", "Artist"));
        assertNull(SongMatcher.getKey("Song", null));
        assertNull(SongMatcher.getKey("Song", "<unknown>"));
        assertNull(SongMatcher.getKey("  ", "  "));
    }

    private static void assertSame(String title1, String artist1, String title2, String artist2) {
        assertNotNull(SongMatcher.getKey(title1, artist1));
        assertEquals(SongMatcher.getKey(title1, artist1), SongMatcher.getKey(title2, artist2));
    }

    private static void assertDifferent(String title1, String artist1, String title2,
            String artist2) {
        assertNotEquals(SongMatcher.getKey(title1, artist1), SongMatcher.getKey(title2, artist2));
    }
}
