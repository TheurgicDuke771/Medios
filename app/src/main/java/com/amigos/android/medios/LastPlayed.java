package com.amigos.android.medios;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

import androidx.annotation.Nullable;
import androidx.annotation.OptIn;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.session.MediaSession.MediaItemsWithStartPosition;

import java.util.List;

/** Remembers the song, so that the play button of a headset can go on with it later. */
final class LastPlayed {
    private static final String PREF_NAME = "medios-last-played";
    private static final String KEY_LIST = "list";
    private static final String KEY_SHUFFLED = "shuffled";
    private static final String KEY_REPEAT = "repeat";
    private static final String KEY_SONG = "song";
    private static final String KEY_POSITION = "position";

    private LastPlayed() {}

    static void saveList(Context context, Uri songs) {
        getPreferences(context).edit().putString(KEY_LIST, songs.toString()).apply();
    }

    static void savePlayOrder(Context context, Player player) {
        getPreferences(context).edit().putBoolean(KEY_SHUFFLED, player.getShuffleModeEnabled())
                .putInt(KEY_REPEAT, player.getRepeatMode()).apply();
    }

    /** Turns shuffle and repeat on or off, as they were the last time. */
    static void restorePlayOrder(Context context, Player player) {
        SharedPreferences preferences = getPreferences(context);
        player.setShuffleModeEnabled(preferences.getBoolean(KEY_SHUFFLED, false));
        player.setRepeatMode(preferences.getInt(KEY_REPEAT, Player.REPEAT_MODE_ALL));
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
