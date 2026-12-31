package com.amigos.android.medios;

import static org.junit.Assert.assertEquals;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.database.Cursor;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.amigos.android.medios.data.MediosContract.MediosEntry;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@RunWith(AndroidJUnit4.class)
public class SongLibraryTest {
    private final ContentResolver resolver = InstrumentationRegistry.getInstrumentation()
            .getTargetContext().getContentResolver();
    private final TestSource first = new TestSource("test-1");
    private final TestSource second = new TestSource("test-2");

    @After
    public void removeSongs() {
        update(first);
        update(second);
    }

    @Test
    public void addsChangesAndRemovesSongs() {
        update(first, "A", "B");
        Map<String, Long> before = getListed(first);
        update(first, "B", "C");
        Map<String, Long> after = getListed(first);

        assertEquals(Arrays.asList("B", "C"), new ArrayList<>(after.keySet()));
        assertEquals("unchanged songs keep their ID", before.get("B"), after.get("B"));
    }

    @Test
    public void leavesOtherSourcesAlone() {
        update(first, "A");
        update(second, "B");
        update(first);

        assertEquals(Collections.emptySet(), getListed(first).keySet());
        assertEquals(Collections.singleton("B"), getListed(second).keySet());
    }

    @Test
    public void keepsSongsOfUnavailableSource() {
        update(first, "A");
        first.songs = null;
        SongLibrary.update(resolver, first);

        assertEquals(Collections.singleton("A"), getListed(first).keySet());
    }

    private void update(TestSource source, String... titles) {
        source.songs = new ArrayList<>();
        for (String title : titles) {
            ContentValues song = new ContentValues();
            for (String column : SongLibrary.SONG_COLUMNS) {
                song.putNull(column);
            }
            song.put(MediosEntry.COLUMN_MUSIC_URI, source.id + ":" + title);
            song.put(MediosEntry.COLUMN_MUSIC_TITLE, title);
            song.put(MediosEntry.COLUMN_MUSIC_ALBUM_ID, "album-1");
            song.put(MediosEntry.COLUMN_MUSIC_TRACK, "1002");
            source.songs.add(song);
        }
        SongLibrary.update(resolver, source);
    }

    /** Returns the IDs of the source's songs in the list, by title. */
    private Map<String, Long> getListed(TestSource source) {
        Map<String, Long> songs = new TreeMap<>();
        try (Cursor cursor = resolver.query(MediosEntry.CONTENT_URI,
                new String[] {MediosEntry.COLUMN_MUSIC_TITLE, MediosEntry._ID},
                MediosEntry.COLUMN_MUSIC_SOURCE + " = ?", new String[] {source.id}, null)) {
            while (cursor.moveToNext()) {
                songs.put(cursor.getString(0), cursor.getLong(1));
            }
        }
        return songs;
    }

    private static class TestSource implements MusicSource {
        final String id;
        List<ContentValues> songs;

        TestSource(String id) {
            this.id = id;
        }

        @Override
        public String getId() {
            return id;
        }

        @Override
        public List<ContentValues> loadSongs() {
            return songs;
        }
    }
}
