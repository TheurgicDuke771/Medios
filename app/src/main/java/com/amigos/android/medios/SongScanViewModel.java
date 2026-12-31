package com.amigos.android.medios;

import android.app.Application;
import android.content.ContentValues;
import android.database.Cursor;
import android.media.MediaMetadataRetriever;
import android.os.Environment;
import android.os.SystemClock;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.amigos.android.medios.data.MediosContract.MediosEntry;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Finds the songs on the phone and adds the new ones to the song list, on a background thread.
 * As a ViewModel, a scan carries on when the screen is rotated.
 */
public class SongScanViewModel extends AndroidViewModel {
    /** How often newly found songs are added to the list. */
    private static final long SAVE_INTERVAL_MS = 500;

    private final MutableLiveData<Progress> progress = new MutableLiveData<>();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private boolean started;
    private volatile boolean cancelled;

    public SongScanViewModel(@NonNull Application application) {
        super(application);
    }

    LiveData<Progress> getProgress() {
        return progress;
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
        // Songs found so far are kept, and the next scan carries on from there
        cancelled = true;
        executor.shutdown();
    }

    private void scan() {
        Set<String> knownTitles = loadKnownTitles();
        progress.postValue(new Progress(true, 0, 0, knownTitles.size()));

        Map<String, File> newSongs = new LinkedHashMap<>();
        findNewSongs(Environment.getExternalStorageDirectory(), knownTitles, newSongs);

        int songCount = knownTitles.size();
        int checked = 0;
        List<ContentValues> unsaved = new ArrayList<>();
        long lastSave = SystemClock.elapsedRealtime();
        for (Map.Entry<String, File> song : newSongs.entrySet()) {
            if (cancelled) {
                break;
            }
            ContentValues values = readSong(song.getKey(), song.getValue());
            if (values != null) {
                unsaved.add(values);
                songCount++;
            }
            checked++;
            if (SystemClock.elapsedRealtime() - lastSave >= SAVE_INTERVAL_MS) {
                save(unsaved);
                lastSave = SystemClock.elapsedRealtime();
            }
            progress.postValue(new Progress(true, checked, newSongs.size(), songCount));
        }
        save(unsaved);
        progress.postValue(new Progress(false, checked, newSongs.size(), songCount));
    }

    private Set<String> loadKnownTitles() {
        Set<String> titles = new HashSet<>();
        try (Cursor cursor = getApplication().getContentResolver().query(MediosEntry.CONTENT_URI,
                new String[] {MediosEntry.COLUMN_MUSIC_TITLE}, null, null, null)) {
            while (cursor.moveToNext()) {
                titles.add(cursor.getString(0));
            }
        }
        return titles;
    }

    /** Titles are unique in the song list, so only the first song with a given title is used. */
    private void findNewSongs(File directory, Set<String> knownTitles, Map<String, File> newSongs) {
        File[] files = directory.listFiles();
        if (files == null) {
            // Scoped storage hides some directories, e.g. Android/data
            return;
        }
        for (File file : files) {
            if (cancelled) {
                return;
            }
            String name = file.getName();
            if (file.isDirectory() && !file.isHidden()) {
                findNewSongs(file, knownTitles, newSongs);
            } else if (name.endsWith(".mp3") || name.endsWith(".m4a") || name.endsWith(".wav")) {
                String title = name.replace(".mp3", "").replace(".m4a", "").replace(".wav", "");
                if (!knownTitles.contains(title) && !newSongs.containsKey(title)) {
                    newSongs.put(title, file);
                }
            }
        }
    }

    /** Returns null if the file can't be read, for example because it is damaged. */
    private static ContentValues readSong(String title, File file) {
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            retriever.setDataSource(file.getPath());
            ContentValues values = new ContentValues();
            values.put(MediosEntry.COLUMN_MUSIC_TITLE, title);
            values.put(MediosEntry.COLUMN_MUSIC_ARTIST,
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST));
            values.put(MediosEntry.COLUMN_MUSIC_ALBUM,
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM));
            values.put(MediosEntry.COLUMN_MUSIC_PATH, file.getAbsolutePath());
            return values;
        } catch (RuntimeException e) {
            Log.w(SongScanViewModel.class.getSimpleName(), "Skipped a song that can't be read", e);
            return null;
        } finally {
            try {
                retriever.release();
            } catch (IOException e) {
                Log.w(SongScanViewModel.class.getSimpleName(), "Could not close a song", e);
            }
        }
    }

    private void save(List<ContentValues> songs) {
        if (!songs.isEmpty()) {
            getApplication().getContentResolver()
                    .bulkInsert(MediosEntry.CONTENT_URI, songs.toArray(new ContentValues[0]));
            songs.clear();
        }
    }

    static final class Progress {
        final boolean running;
        /** New songs checked so far, and in total. The total is 0 until it is known. */
        final int checked, total;
        /** All songs in the list, including those from earlier scans. */
        final int songCount;

        Progress(boolean running, int checked, int total, int songCount) {
            this.running = running;
            this.checked = checked;
            this.total = total;
            this.songCount = songCount;
        }
    }
}
