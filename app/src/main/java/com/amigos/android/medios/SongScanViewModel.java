package com.amigos.android.medios;

import android.app.Application;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.database.Cursor;
import android.os.Build;
import android.provider.MediaStore;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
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
    static final String IS_SONG = MediaStore.Audio.Media.IS_MUSIC + " != 0 AND "
            + MediaStore.Audio.Media.DURATION + " >= " + MIN_DURATION_MS + " AND "
            + MediaStore.Audio.Media.DATA + " NOT LIKE '%/WhatsApp%Voice Notes/%'";

    private static final String[] SONG_COLUMNS = {
            MediosEntry.COLUMN_MUSIC_PATH,
            MediosEntry.COLUMN_MUSIC_TITLE,
            MediosEntry.COLUMN_MUSIC_ARTIST,
            MediosEntry.COLUMN_MUSIC_ALBUM,
            MediosEntry.COLUMN_MUSIC_ALBUM_ID,
            MediosEntry.COLUMN_MUSIC_ALBUM_ARTIST,
            MediosEntry.COLUMN_MUSIC_TRACK
    };

    private final MutableLiveData<Integer> songCount = new MutableLiveData<>();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    /** The hidden folders at the last scan, or null before the first one. */
    private Set<String> hiddenFolders;
    private volatile boolean hasHiddenSongs;

    public SongScanViewModel(@NonNull Application application) {
        super(application);
    }

    /** The number of songs on the phone, once the scan is done. */
    LiveData<Integer> getSongCount() {
        return songCount;
    }

    /** Whether the last scan left out songs because of the folders they are in. */
    boolean hasHiddenSongs() {
        return hasHiddenSongs;
    }

    /**
     * Starts the scan, unless this screen has already done so with the same hidden folders. Needs
     * {@link AudioPermission}.
     */
    void start() {
        Set<String> hidden = HiddenFolders.load(getApplication());
        if (!hidden.equals(hiddenFolders)) {
            hiddenFolders = hidden;
            executor.execute(() -> scan(hidden));
        }
    }

    @Override
    protected void onCleared() {
        executor.shutdown();
    }

    private void scan(Set<String> hidden) {
        ContentResolver resolver = getApplication().getContentResolver();
        // Starts with every listed song. The ones that are still on the phone, with the same
        // details, are taken out below. The rest are removed from the list.
        Map<List<String>, Long> outdated = loadListedSongs(resolver);
        List<ContentValues> added = new ArrayList<>();
        // Used to list a song once if it is saved in several folders
        Set<List<String>> found = new HashSet<>();
        boolean foundHidden = false;

        List<String> projection = new ArrayList<>(Arrays.asList(
                MediaStore.Audio.Media.DATA,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.SIZE,
                MediaStore.Audio.Media.ALBUM_ID,
                MediaStore.Audio.Media.TRACK
        ));
        // Older versions of Android don't share the album artist with apps
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            projection.add(MediaStore.Audio.Media.ALBUM_ARTIST);
        }
        try (Cursor cursor = resolver.query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection.toArray(new String[0]), IS_SONG, null, MediaStore.Audio.Media.DATA)) {
            if (cursor == null) {
                // The index is not available, so leave the list as it is
                return;
            }
            while (cursor.moveToNext()) {
                if (HiddenFolders.isHidden(hidden, new File(cursor.getString(0)).getParent())) {
                    foundHidden = true;
                    continue;
                }
                // Different songs may share a title and artist, but not the exact length and size too
                // Without a title tag, the title is the file name, which ends in (1) if downloaded again
                String title = cursor.getString(1);
                String artist = cursor.getString(2);
                boolean isCopy = !found.add(Arrays.asList(title.replaceFirst(" ?\\(\\d+\\)$", ""),
                        artist, cursor.getString(4), cursor.getString(5)));
                if (isCopy) {
                    continue;
                }
                String albumArtist = cursor.getColumnCount() > 8
                        ? unknownToNull(cursor.getString(8)) : null;
                List<String> song = Arrays.asList(cursor.getString(0), title,
                        unknownToNull(artist), unknownToNull(cursor.getString(3)),
                        cursor.getString(6), albumArtist, cursor.getString(7));
                if (outdated.remove(song) == null) {
                    added.add(toContentValues(song));
                }
            }
        }

        // Paths are unique, so remove songs before adding them again with new details
        if (!outdated.isEmpty()) {
            resolver.delete(MediosEntry.CONTENT_URI,
                    MediosEntry._ID + " IN (" + TextUtils.join(",", outdated.values()) + ")", null);
        }
        if (!added.isEmpty()) {
            resolver.bulkInsert(MediosEntry.CONTENT_URI, added.toArray(new ContentValues[0]));
        }
        hasHiddenSongs = foundHidden;
        songCount.postValue(found.size());
    }

    @Nullable
    private static String unknownToNull(@Nullable String name) {
        return MediaStore.UNKNOWN_STRING.equals(name) ? null : name;
    }

    /** Returns the ID of each song in the list, by its values for {@link #SONG_COLUMNS}. */
    private static Map<List<String>, Long> loadListedSongs(ContentResolver resolver) {
        Map<List<String>, Long> songs = new HashMap<>();
        try (Cursor cursor = resolver.query(MediosEntry.CONTENT_URI, null, null, null, null)) {
            int id = cursor.getColumnIndexOrThrow(MediosEntry._ID);
            while (cursor.moveToNext()) {
                List<String> song = new ArrayList<>();
                for (String column : SONG_COLUMNS) {
                    song.add(cursor.getString(cursor.getColumnIndexOrThrow(column)));
                }
                songs.put(song, cursor.getLong(id));
            }
        }
        return songs;
    }

    private static ContentValues toContentValues(List<String> song) {
        ContentValues values = new ContentValues();
        for (int i = 0; i < SONG_COLUMNS.length; i++) {
            values.put(SONG_COLUMNS[i], song.get(i));
        }
        return values;
    }
}
