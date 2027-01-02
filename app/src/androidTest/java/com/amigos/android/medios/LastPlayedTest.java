package com.amigos.android.medios;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;

import androidx.media3.common.MediaItem;
import androidx.media3.session.MediaSession.MediaItemsWithStartPosition;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.amigos.android.medios.data.MediosContract.MediosEntry;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class LastPlayedTest {
    private static final String SOURCE = "test-last-played";
    private static final Uri SONGS = MediosEntry.songsBySource(SOURCE);

    private final Context context =
            InstrumentationRegistry.getInstrumentation().getTargetContext();

    @Before
    public void addSongs() {
        for (String title : new String[] {"A", "B", "C"}) {
            ContentValues song = new ContentValues();
            song.put(MediosEntry.COLUMN_MUSIC_URI, SOURCE + ":" + title);
            song.put(MediosEntry.COLUMN_MUSIC_TITLE, title);
            song.put(MediosEntry.COLUMN_MUSIC_SOURCE, SOURCE);
            context.getContentResolver().insert(MediosEntry.CONTENT_URI, song);
        }
        LastPlayed.saveList(context, SONGS, false);
    }

    @After
    public void removeSongs() {
        context.getContentResolver().delete(MediosEntry.CONTENT_URI,
                MediosEntry.COLUMN_MUSIC_SOURCE + "=?", new String[] {SOURCE});
    }

    @Test
    public void goesOnWithSameSong() {
        MediaItem song = Playlist.load(context, SONGS).get(1);
        LastPlayed.saveSong(context, song, 5_000);

        MediaItemsWithStartPosition last = LastPlayed.load(context);
        assertEquals(3, last.mediaItems.size());
        assertEquals(song.mediaId, last.mediaItems.get(last.startIndex).mediaId);
        assertEquals(5_000, last.startPositionMs);
    }

    @Test
    public void remembersShuffle() {
        LastPlayed.saveList(context, SONGS, true);
        assertTrue(LastPlayed.isShuffled(context));
        LastPlayed.saveList(context, SONGS, false);
        assertFalse(LastPlayed.isShuffled(context));
    }

    @Test
    public void startsOverIfSongIsGone() {
        LastPlayed.saveSong(context, new MediaItem.Builder().setMediaId("gone").build(), 5_000);

        MediaItemsWithStartPosition last = LastPlayed.load(context);
        assertEquals(0, last.startIndex);
        assertEquals(0, last.startPositionMs);
    }

    @Test
    public void hasNothingIfAllSongsAreGone() {
        removeSongs();
        assertNull(LastPlayed.load(context));
    }
}
