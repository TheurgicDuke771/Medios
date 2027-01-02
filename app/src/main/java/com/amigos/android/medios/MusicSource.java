package com.amigos.android.medios;

import android.content.ContentValues;

import androidx.annotation.WorkerThread;

import com.amigos.android.medios.data.MediosContract.MediosEntry;

import java.util.List;
import java.util.function.Consumer;

/** Somewhere that songs come from. {@link SongLibrary} adds them to the song list. */
interface MusicSource {
    /** Saved with each song as {@link MediosEntry#COLUMN_MUSIC_SOURCE}. */
    String getId();

    /**
     * Finds all songs of this source, and passes them on in one or more parts, so that the first
     * ones can be shown early. Each song has text or null for all of
     * {@link SongLibrary#SONG_COLUMNS}. Returns false if the source is not available right now, or
     * stops being so before all songs are found.
     */
    @WorkerThread
    boolean loadSongs(Consumer<List<ContentValues>> handler);
}
