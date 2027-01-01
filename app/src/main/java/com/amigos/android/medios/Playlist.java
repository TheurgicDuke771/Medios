package com.amigos.android.medios;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;

import androidx.annotation.Nullable;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;

import com.amigos.android.medios.data.MediosContract.MediosEntry;

import java.util.ArrayList;
import java.util.List;

/** Turns a list of songs into what the player needs. */
final class Playlist {
    private Playlist() {}

    /** @param songs The address of a song list, such as {@link MediosEntry#CONTENT_URI} */
    static List<MediaItem> load(Context context, Uri songs) {
        String[] projection = {
                MediosEntry._ID,
                MediosEntry.COLUMN_MUSIC_TITLE,
                MediosEntry.COLUMN_MUSIC_ARTIST,
                MediosEntry.COLUMN_MUSIC_URI,
                MediosEntry.COLUMN_MUSIC_COVER
        };
        List<MediaItem> playlist = new ArrayList<>();
        try (Cursor cursor = context.getContentResolver().query(songs, projection,
                null, null, null)) {
            while (cursor.moveToNext()) {
                Uri uri = Uri.parse(cursor.getString(3));
                // Files have their cover inside
                String cover = isFile(uri) ? null : cursor.getString(4);
                playlist.add(new MediaItem.Builder()
                        .setMediaId(cursor.getString(0))
                        .setRequestMetadata(new MediaItem.RequestMetadata.Builder().setMediaUri(uri).build())
                        .setMediaMetadata(new MediaMetadata.Builder()
                                .setTitle(cursor.getString(1))
                                .setArtist(cursor.getString(2))
                                .setArtworkUri(cover == null ? null : Uri.parse(cover))
                                .build())
                        .build());
            }
        }
        return playlist;
    }

    /** Returns -1 if the song is not in the playlist. */
    static int indexOf(List<MediaItem> playlist, @Nullable String mediaId) {
        for (int i = 0; i < playlist.size(); i++) {
            if (playlist.get(i).mediaId.equals(mediaId)) {
                return i;
            }
        }
        return -1;
    }

    static boolean isFile(Uri song) {
        return ContentResolver.SCHEME_FILE.equals(song.getScheme());
    }
}
