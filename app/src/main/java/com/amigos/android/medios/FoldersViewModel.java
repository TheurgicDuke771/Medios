package com.amigos.android.medios;

import android.app.Application;
import android.content.Context;
import android.database.Cursor;
import android.os.storage.StorageManager;
import android.os.storage.StorageVolume;
import android.provider.MediaStore;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Finds the folders with songs, including hidden ones, on a background thread. */
public class FoldersViewModel extends AndroidViewModel {
    static class Folder {
        final String path;
        final String name;
        /** Where the folder is, without the technical name of the storage. */
        final String location;
        /** Includes the songs in folders inside this one. */
        final int songCount;

        Folder(String path, String name, String location, int songCount) {
            this.path = path;
            this.name = name;
            this.location = location;
            this.songCount = songCount;
        }
    }

    private final MutableLiveData<List<Folder>> folders = new MutableLiveData<>();

    public FoldersViewModel(@NonNull Application application) {
        super(application);
        new Thread(() -> folders.postValue(loadFolders(application))).start();
    }

    LiveData<List<Folder>> getFolders() {
        return folders;
    }

    private static List<Folder> loadFolders(Context context) {
        Map<String, Integer> songsDirectlyIn = new HashMap<>();
        // Sorted so that each folder is followed by the folders inside it
        Map<String, Integer> songCounts = new TreeMap<>((a, b) -> {
            int result = sortKey(a).compareToIgnoreCase(sortKey(b));
            return result != 0 ? result : a.compareTo(b);
        });
        try (Cursor cursor = context.getContentResolver().query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                new String[] {MediaStore.Audio.Media.DATA},
                SongScanViewModel.IS_SONG, null, null)) {
            while (cursor != null && cursor.moveToNext()) {
                songsDirectlyIn.merge(new File(cursor.getString(0)).getParent(), 1, Integer::sum);
            }
        }
        // Top-level folders are always listed, even if all of their songs are in folders inside them
        for (String folder : songsDirectlyIn.keySet()) {
            List<String> parents = HiddenFolders.withParents(folder);
            songCounts.put(folder, 0);
            songCounts.put(parents.get(parents.size() - 1), 0);
        }
        songsDirectlyIn.forEach((folder, songs) -> {
            for (String parent : HiddenFolders.withParents(folder)) {
                songCounts.computeIfPresent(parent, (path, count) -> count + songs);
            }
        });
        List<Folder> folders = new ArrayList<>();
        songCounts.forEach((path, songs) -> folders.add(createFolder(context, path, songs)));
        return folders;
    }

    private static String sortKey(String path) {
        return path.replace('/', '\0');
    }

    private static Folder createFolder(Context context, String path, int songCount) {
        StorageVolume volume = context.getSystemService(StorageManager.class)
                .getStorageVolume(new File(path));
        String storage = volume == null ? "" : volume.getDescription(context);
        String location = HiddenFolders.STORAGE.matcher(path).replaceFirst("");
        if (location.isEmpty()) {
            return new Folder(path, storage, context.getString(R.string.not_in_folder), songCount);
        }
        location = volume == null || volume.isPrimary() ? location.substring(1) : storage + location;
        return new Folder(path, location.substring(location.lastIndexOf('/') + 1), location, songCount);
    }
}
