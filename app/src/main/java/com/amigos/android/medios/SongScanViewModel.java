package com.amigos.android.medios;

import android.app.Application;
import android.content.ContentResolver;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Brings the song list up to date with the {@link MusicSource}s, on a background thread. */
public class SongScanViewModel extends AndroidViewModel {
    private final MutableLiveData<Integer> songCount = new MutableLiveData<>();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    /** The hidden folders at the last scan, or null before the first one. */
    private Set<String> hiddenFolders;
    private volatile boolean hasHiddenSongs;

    public SongScanViewModel(@NonNull Application application) {
        super(application);
    }

    /** The number of songs in the list, once the scan is done. */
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
        PhoneMusicSource phone = new PhoneMusicSource(resolver, hidden);
        SongLibrary.update(resolver, phone);
        hasHiddenSongs = phone.hasHiddenSongs();
        songCount.postValue(SongLibrary.countSongs(resolver));
    }
}
