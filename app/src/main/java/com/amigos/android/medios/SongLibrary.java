package com.amigos.android.medios;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.database.Cursor;
import android.text.TextUtils;

import androidx.annotation.WorkerThread;

import com.amigos.android.medios.data.MediosContract.MediosEntry;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Keeps the song list in step with the {@link MusicSource}s. */
final class SongLibrary {
    /** What a {@link MusicSource} provides for each song. */
    static final String[] SONG_COLUMNS = {
            MediosEntry.COLUMN_MUSIC_URI,
            MediosEntry.COLUMN_MUSIC_TITLE,
            MediosEntry.COLUMN_MUSIC_ARTIST,
            MediosEntry.COLUMN_MUSIC_ALBUM,
            MediosEntry.COLUMN_MUSIC_ALBUM_ID,
            MediosEntry.COLUMN_MUSIC_ALBUM_ARTIST,
            MediosEntry.COLUMN_MUSIC_TRACK,
            MediosEntry.COLUMN_MUSIC_COVER,
            MediosEntry.COLUMN_MUSIC_DURATION
    };

    private SongLibrary() {}

    /**
     * Adds, changes and removes songs of this source. Those of other sources stay as they are.
     *
     * @param onSongsAdded Called after each part of the songs, as there may be more to come
     */
    @WorkerThread
    static void update(ContentResolver resolver, MusicSource source, Runnable onSongsAdded) {
        // Starts with every listed song. The ones that the source still has, with the same details,
        // are taken out below. The rest are removed from the list.
        Map<ContentValues, Long> outdated = loadListedSongs(resolver, source);
        Map<String, ContentValues> listed = new HashMap<>();
        for (ContentValues song : outdated.keySet()) {
            listed.put(song.getAsString(MediosEntry.COLUMN_MUSIC_URI), song);
        }

        boolean complete = source.loadSongs(songs -> {
            List<ContentValues> added = new ArrayList<>();
            List<Long> changed = new ArrayList<>();
            for (ContentValues song : songs) {
                if (outdated.remove(song) != null) {
                    continue;
                }
                Long id = outdated.remove(
                        listed.get(song.getAsString(MediosEntry.COLUMN_MUSIC_URI)));
                if (id != null) {
                    changed.add(id);
                }
                ContentValues row = new ContentValues(song);
                row.put(MediosEntry.COLUMN_MUSIC_SOURCE, source.getId());
                added.add(row);
            }
            // URIs are unique, so remove songs before adding them again with new details
            remove(resolver, changed);
            if (!added.isEmpty()) {
                resolver.bulkInsert(MediosEntry.CONTENT_URI, added.toArray(new ContentValues[0]));
            }
            onSongsAdded.run();
        });
        if (complete) {
            remove(resolver, outdated.values());
        }
    }

    private static void remove(ContentResolver resolver, Collection<Long> ids) {
        if (!ids.isEmpty()) {
            resolver.delete(MediosEntry.CONTENT_URI,
                    MediosEntry._ID + " IN (" + TextUtils.join(",", ids) + ")", null);
        }
    }

    /** Removes the songs of all other sources, such as a server that was signed out of. */
    @WorkerThread
    static void removeOtherSources(ContentResolver resolver, List<MusicSource> sources) {
        String[] ids = new String[sources.size()];
        String[] placeholders = new String[sources.size()];
        for (int i = 0; i < ids.length; i++) {
            ids[i] = sources.get(i).getId();
            placeholders[i] = "?";
        }
        resolver.delete(MediosEntry.CONTENT_URI, MediosEntry.COLUMN_MUSIC_SOURCE
                + " NOT IN (" + TextUtils.join(",", placeholders) + ")", ids);
    }

    /** The number of songs in the list, from all sources. */
    @WorkerThread
    static int countSongs(ContentResolver resolver) {
        try (Cursor cursor = resolver.query(MediosEntry.CONTENT_URI,
                new String[] {MediosEntry._ID}, null, null, MediosEntry._ID)) {
            return cursor.getCount();
        }
    }

    /** Returns the ID of each listed song, by its {@link #SONG_COLUMNS}. */
    private static Map<ContentValues, Long> loadListedSongs(ContentResolver resolver,
            MusicSource source) {
        Map<ContentValues, Long> songs = new HashMap<>();
        try (Cursor cursor = resolver.query(MediosEntry.songsBySource(source.getId()), null,
                null, null, MediosEntry._ID)) {
            int id = cursor.getColumnIndexOrThrow(MediosEntry._ID);
            while (cursor.moveToNext()) {
                ContentValues song = new ContentValues();
                for (String column : SONG_COLUMNS) {
                    song.put(column, cursor.getString(cursor.getColumnIndexOrThrow(column)));
                }
                songs.put(song, cursor.getLong(id));
            }
        }
        return songs;
    }
}
