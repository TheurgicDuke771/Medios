package com.amigos.android.medios;

import android.content.ContentValues;

import androidx.annotation.Nullable;
import androidx.annotation.WorkerThread;

import com.amigos.android.medios.data.MediosContract.MediosEntry;

import java.util.List;

/** Somewhere that songs come from. {@link SongLibrary} adds them to the song list. */
interface MusicSource {
    /** Saved with each song as {@link MediosEntry#COLUMN_MUSIC_SOURCE}. */
    String getId();

    /**
     * Finds all songs of this source. Each has text or null for all of
     * {@link SongLibrary#SONG_COLUMNS}. Returns null if the source is not available right now.
     */
    @WorkerThread
    @Nullable
    List<ContentValues> loadSongs();
}
