package com.amigos.android.medios;

import android.app.Application;
import android.content.ContentResolver;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Brings the song list up to date with the {@link MusicSource}s, on a background thread. */
public class SongScanViewModel extends AndroidViewModel {
    private final MutableLiveData<Integer> songCount = new MutableLiveData<>();
    private final MutableLiveData<Boolean> scanning = new MutableLiveData<>(false);
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    /** What the last scan was based on, or null before the first one. */
    private List<Object> scanned;
    private volatile boolean hasHiddenSongs;

    public SongScanViewModel(@NonNull Application application) {
        super(application);
    }

    /** The number of songs in the list, or null while it's empty and the scan is not done. */
    LiveData<Integer> getSongCount() {
        return songCount;
    }

    LiveData<Boolean> isScanning() {
        return scanning;
    }

    /** Whether the last scan left out songs because of the folders they are in. */
    boolean hasHiddenSongs() {
        return hasHiddenSongs;
    }

    /** Starts the scan, unless this screen has already done so and no settings have changed. */
    void start() {
        Application context = getApplication();
        boolean phoneAllowed = AudioPermission.isGranted(context);
        Set<String> hidden = HiddenFolders.load(context);
        EmbyServer server = EmbyServer.load(context);
        List<Object> settings = Arrays.asList(phoneAllowed, hidden, String.valueOf(server));
        if (settings.equals(scanned)) {
            return;
        }
        scanned = settings;
        songCount.setValue(null);
        executor.execute(() -> {
            scanning.postValue(true);
            List<MusicSource> sources = new ArrayList<>();
            PhoneMusicSource phone = new PhoneMusicSource(context.getContentResolver(), hidden);
            if (phoneAllowed) {
                sources.add(phone);
            }
            if (server != null) {
                sources.add(new EmbyMusicSource(context, server));
            }
            scan(context.getContentResolver(), sources);
            hasHiddenSongs = phone.hasHiddenSongs();
            songCount.postValue(SongLibrary.countSongs(context.getContentResolver()));
            scanning.postValue(false);
        });
    }

    @Override
    protected void onCleared() {
        executor.shutdown();
    }

    private void scan(ContentResolver resolver, List<MusicSource> sources) {
        SongLibrary.removeOtherSources(resolver, sources);
        for (MusicSource source : sources) {
            // Servers can take a while, so show the songs that are there already
            showSongs(resolver);
            SongLibrary.update(resolver, source, () -> showSongs(resolver));
        }
    }

    private void showSongs(ContentResolver resolver) {
        int count = SongLibrary.countSongs(resolver);
        if (count > 0) {
            songCount.postValue(count);
        }
    }
}
