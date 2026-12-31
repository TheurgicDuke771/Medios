package com.amigos.android.medios;

import android.app.Application;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.database.Cursor;
import android.provider.MediaStore;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.amigos.android.medios.data.MediosContract.MediosEntry;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Brings the song list up to date with the music on the phone, on a background thread. Android
 * keeps an index of all audio files, so there is no need to search for them or open them.
 */
public class SongScanViewModel extends AndroidViewModel {
    /** Leaves out message tones and sound effects. */
    private static final int MIN_DURATION_MS = 10_000;

    /**
     * Android doesn't count ringtones, notifications, alarms and recordings as music, based on the
     * folder they are in. Files it can't read have no duration, so they are left out too.
     * It does count voice messages from WhatsApp and WhatsApp Business, so they are left out here.
     */
    private static final String IS_SONG = MediaStore.Audio.Media.IS_MUSIC + " != 0 AND "
            + MediaStore.Audio.Media.DURATION + " >= " + MIN_DURATION_MS + " AND "
            + MediaStore.Audio.Media.DATA + " NOT LIKE '%/WhatsApp%Voice Notes/%'";

    private final MutableLiveData<Integer> songCount = new MutableLiveData<>();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private boolean started;

    public SongScanViewModel(@NonNull Application application) {
        super(application);
    }

    /** The number of songs on the phone, once the scan is done. */
    LiveData<Integer> getSongCount() {
        return songCount;
    }

    /** Starts the scan, unless this screen has already done so. Needs {@link AudioPermission}. */
    void start() {
        if (!started) {
            started = true;
            executor.execute(this::scan);
        }
    }

    @Override
    protected void onCleared() {
        executor.shutdown();
    }

    private void scan() {
        ContentResolver resolver = getApplication().getContentResolver();
        // Starts with every listed song. The ones still on the phone are taken out below.
        Map<String, Long> missing = loadListedSongs(resolver);
        List<ContentValues> added = new ArrayList<>();
        // Used to list a song once if it is saved in several folders
        Set<List<String>> found = new HashSet<>();

        String[] projection = {
                MediaStore.Audio.Media.DATA,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.SIZE
        };
        try (Cursor cursor = resolver.query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection, IS_SONG, null, MediaStore.Audio.Media.DATA)) {
            if (cursor == null) {
                // The index is not available, so leave the list as it is
                return;
            }
            while (cursor.moveToNext()) {
                // Different songs may share a title and artist, but not the exact length and size too
                // Without a title tag, the title is the file name, which ends in (1) if downloaded again
                String title = cursor.getString(3).replaceFirst(" ?\\(\\d+\\)$", "");
                boolean isCopy = !found.add(Arrays.asList(
                        title, cursor.getString(1), cursor.getString(4), cursor.getString(5)));
                if (isCopy) {
                    continue;
                }
                String path = cursor.getString(0);
                if (missing.remove(path) == null) {
                    added.add(createSong(path, cursor.getString(1), cursor.getString(2)));
                }
            }
        }

        if (!missing.isEmpty()) {
            resolver.delete(MediosEntry.CONTENT_URI,
                    MediosEntry._ID + " IN (" + TextUtils.join(",", missing.values()) + ")", null);
        }
        if (!added.isEmpty()) {
            resolver.bulkInsert(MediosEntry.CONTENT_URI, added.toArray(new ContentValues[0]));
        }
        songCount.postValue(found.size());
    }

    /** Returns the ID of each song in the list, by path. */
    private static Map<String, Long> loadListedSongs(ContentResolver resolver) {
        Map<String, Long> songs = new HashMap<>();
        try (Cursor cursor = resolver.query(MediosEntry.CONTENT_URI,
                new String[] {MediosEntry.COLUMN_MUSIC_PATH, MediosEntry._ID}, null, null, null)) {
            while (cursor.moveToNext()) {
                songs.put(cursor.getString(0), cursor.getLong(1));
            }
        }
        return songs;
    }

    private static ContentValues createSong(String path, String artist, String album) {
        String name = new File(path).getName();
        int extension = name.lastIndexOf('.');
        ContentValues values = new ContentValues();
        values.put(MediosEntry.COLUMN_MUSIC_TITLE, extension > 0 ? name.substring(0, extension) : name);
        values.put(MediosEntry.COLUMN_MUSIC_ARTIST,
                MediaStore.UNKNOWN_STRING.equals(artist) ? null : artist);
        values.put(MediosEntry.COLUMN_MUSIC_ALBUM, album);
        values.put(MediosEntry.COLUMN_MUSIC_PATH, path);
        return values;
    }
}
