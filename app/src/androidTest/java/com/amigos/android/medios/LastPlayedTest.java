package com.amigos.android.medios;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;

import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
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
        LastPlayed.saveList(context, SONGS);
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
    public void remembersShuffleAndRepeat() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            ExoPlayer player = new ExoPlayer.Builder(context).build();
            player.setShuffleModeEnabled(true);
            player.setRepeatMode(Player.REPEAT_MODE_OFF);
            LastPlayed.savePlayOrder(context, player);

            player.setShuffleModeEnabled(false);
            player.setRepeatMode(Player.REPEAT_MODE_ONE);
            LastPlayed.restorePlayOrder(context, player);
            assertTrue(player.getShuffleModeEnabled());
            assertEquals(Player.REPEAT_MODE_OFF, player.getRepeatMode());

            player.setShuffleModeEnabled(false);
            player.setRepeatMode(Player.REPEAT_MODE_ALL);
            LastPlayed.savePlayOrder(context, player);
            player.release();
        });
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
