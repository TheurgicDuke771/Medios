package com.amigos.android.medios;

import static org.junit.Assert.assertEquals;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.amigos.android.medios.data.MediosContract.AlbumEntry;
import com.amigos.android.medios.data.MediosContract.MediosEntry;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Songs and albums that are both on the phone and on a server. */
@RunWith(AndroidJUnit4.class)
public class SongCopiesTest {
    private static final String PHONE = MediosEntry.SOURCE_PHONE;
    private static final String SERVER = "test-server";

    private final ContentResolver resolver = InstrumentationRegistry.getInstrumentation()
            .getTargetContext().getContentResolver();

    @After
    public void removeSongs() {
        resolver.delete(MediosEntry.CONTENT_URI, MediosEntry.COLUMN_MUSIC_URI + " LIKE 'test:%'", null);
    }

    @Test
    public void listsSongOnce() {
        add(song(SERVER, "Song", 200_900, "Album", 1), song(PHONE, "song", 200_000, "Album", 1));
        assertEquals(Collections.singletonList("phone/song"), getSongs(MediosEntry.CONTENT_URI));
    }

    @Test
    public void listsOtherVersions() {
        add(song(PHONE, "Song", 200_000, "Album", 1), song(SERVER, "Song", 260_000, "Live", 1));
        assertEquals(Arrays.asList("phone/Song", "test-server/Song"),
                getSongs(MediosEntry.CONTENT_URI));
    }

    @Test
    public void listsDifferentSongsWithSameName() {
        add(song(PHONE, "Intro", 83_000, "First Hits", 1),
                song(SERVER, "Intro", 82_000, "Second Hits", 1));
        assertEquals(Arrays.asList("phone/Intro", "test-server/Intro"),
                getSongs(MediosEntry.CONTENT_URI));
    }

    @Test
    public void listsServerSongAgainIfDeletedFromPhone() {
        add(song(PHONE, "Song", 200_000, "Album", 1), song(SERVER, "Song", 200_000, "Album", 1));
        resolver.delete(MediosEntry.CONTENT_URI, MediosEntry.COLUMN_MUSIC_URI + " = ?",
                new String[] {"test:phone/Song/Album"});
        assertEquals(Collections.singletonList("test-server/Song"),
                getSongs(MediosEntry.CONTENT_URI));
    }

    @Test
    public void listsSameAlbumOnPhone() {
        add(song(PHONE, "A", 100_000, "Album", 1), song(SERVER, "A", 100_000, "Album", 1));
        assertEquals(Collections.singletonList("test:phone:Album"), getAlbums());
    }

    @Test
    public void completesAlbumFromServer() {
        add(song(PHONE, "B", 100_000, "Album", 2), song(SERVER, "A", 100_000, "Album", 1),
                song(SERVER, "B", 100_000, "Album", 2), song(SERVER, "C", 100_000, "Album", 3));
        assertEquals(Collections.singletonList("test:test-server:Album"), getAlbums());
        assertEquals(Arrays.asList("test-server/A", "phone/B", "test-server/C"),
                getSongs(MediosEntry.songsByAlbum("test:test-server:Album")));
    }

    @Test
    public void sortsAlbumByItsOwnTrackNumbers() {
        add(song(PHONE, "B", 100_000, "Hits", 9), song(SERVER, "A", 100_000, "Album", 1),
                song(SERVER, "B", 100_000, "Album", 2), song(SERVER, "C", 100_000, "Album", 3));
        assertEquals(Arrays.asList("test-server/A", "phone/B", "test-server/C"),
                getSongs(MediosEntry.songsByAlbum("test:test-server:Album")));
    }

    @Test
    public void listsDifferentAlbumsWithSameSong() {
        add(song(PHONE, "A", 100_000, "Album", 1), song(SERVER, "A", 100_000, "Hits", 1));
        assertEquals(Arrays.asList("test:phone:Album", "test:test-server:Hits"), getAlbums());
    }

    @Test
    public void listsBothAlbumsIfEachHasMore() {
        add(song(PHONE, "A", 100_000, "Album", 1), song(PHONE, "Bonus", 100_000, "Album", 2),
                song(SERVER, "A", 100_000, "Album", 1), song(SERVER, "B", 100_000, "Album", 2));
        assertEquals(Arrays.asList("test:phone:Album", "test:test-server:Album"), getAlbums());
    }

    private void add(ContentValues... songs) {
        resolver.bulkInsert(MediosEntry.CONTENT_URI, songs);
    }

    private static ContentValues song(String source, String title, long duration, String album,
            int track) {
        ContentValues song = new ContentValues();
        song.put(MediosEntry.COLUMN_MUSIC_SOURCE, source);
        song.put(MediosEntry.COLUMN_MUSIC_URI, "test:" + source + "/" + title + "/" + album);
        song.put(MediosEntry.COLUMN_MUSIC_TITLE, title);
        song.put(MediosEntry.COLUMN_MUSIC_ARTIST, "Test artist");
        song.put(MediosEntry.COLUMN_MUSIC_ALBUM, album);
        song.put(MediosEntry.COLUMN_MUSIC_ALBUM_ID, "test:" + source + ":" + album);
        song.put(MediosEntry.COLUMN_MUSIC_TRACK, track);
        song.put(MediosEntry.COLUMN_MUSIC_DURATION, duration);
        return song;
    }

    /** Returns the source and title of the test's songs. */
    private List<String> getSongs(Uri uri) {
        List<String> songs = new ArrayList<>();
        try (Cursor cursor = resolver.query(uri, new String[] {MediosEntry.COLUMN_MUSIC_SOURCE,
                MediosEntry.COLUMN_MUSIC_TITLE, MediosEntry.COLUMN_MUSIC_URI}, null, null, null)) {
            while (cursor.moveToNext()) {
                if (cursor.getString(2).startsWith("test:")) {
                    songs.add(cursor.getString(0) + "/" + cursor.getString(1));
                }
            }
        }
        return songs;
    }

    private List<String> getAlbums() {
        List<String> albums = new ArrayList<>();
        try (Cursor cursor = resolver.query(AlbumEntry.CONTENT_URI, null, null, null, null)) {
            int id = cursor.getColumnIndexOrThrow(MediosEntry.COLUMN_MUSIC_ALBUM_ID);
            while (cursor.moveToNext()) {
                if (cursor.getString(id).startsWith("test:")) {
                    albums.add(cursor.getString(id));
                }
            }
        }
        Collections.sort(albums);
        return albums;
    }
}
