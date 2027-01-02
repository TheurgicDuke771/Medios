package com.amigos.android.medios;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

import androidx.annotation.Nullable;
import androidx.annotation.OptIn;
import androidx.media3.common.MediaItem;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.session.MediaSession.MediaItemsWithStartPosition;

import java.util.List;

/** Remembers the song, so that the play button of a headset can go on with it later. */
final class LastPlayed {
    private static final String PREF_NAME = "medios-last-played";
    private static final String KEY_LIST = "list";
    private static final String KEY_SHUFFLED = "shuffled";
    private static final String KEY_SONG = "song";
    private static final String KEY_POSITION = "position";

    private LastPlayed() {}

    static void saveList(Context context, Uri songs, boolean shuffled) {
        getPreferences(context).edit().putString(KEY_LIST, songs.toString())
                .putBoolean(KEY_SHUFFLED, shuffled).apply();
    }

    /** Whether the list was played in random order. */
    static boolean isShuffled(Context context) {
        return getPreferences(context).getBoolean(KEY_SHUFFLED, false);
    }

    static void saveSong(Context context, MediaItem song, long positionMs) {
        getPreferences(context).edit().putString(KEY_SONG, song.mediaId)
                .putLong(KEY_POSITION, positionMs).apply();
    }

    /** Returns null if nothing was played yet, or if none of the songs are left. */
    @OptIn(markerClass = UnstableApi.class) // For MediaItemsWithStartPosition
    @Nullable
    static MediaItemsWithStartPosition load(Context context) {
        SharedPreferences preferences = getPreferences(context);
        String songs = preferences.getString(KEY_LIST, null);
        if (songs == null) {
            return null;
        }
        List<MediaItem> playlist = Playlist.load(context, Uri.parse(songs));
        if (playlist.isEmpty()) {
            return null;
        }
        int index = Playlist.indexOf(playlist, preferences.getString(KEY_SONG, null));
        return index == -1 ? new MediaItemsWithStartPosition(playlist, 0, 0)
                : new MediaItemsWithStartPosition(playlist, index,
                        preferences.getLong(KEY_POSITION, 0));
    }

    private static SharedPreferences getPreferences(Context context) {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }
}
