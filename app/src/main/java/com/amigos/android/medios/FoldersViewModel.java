package com.amigos.android.medios;

import android.app.Application;
import android.content.Context;
import android.database.Cursor;
import android.os.storage.StorageManager;
import android.os.storage.StorageVolume;
import android.provider.MediaStore;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
        /** The closest listed folder that this one is in, or null for top-level folders. */
        @Nullable final Folder parent;
        /** The number of listed folders that this one is in. */
        final int depth;
        /** Whether other listed folders are inside this one. */
        boolean hasFolders;

        Folder(String path, String name, String location, int songCount, @Nullable Folder parent) {
            this.path = path;
            this.name = name;
            this.location = location;
            this.songCount = songCount;
            this.parent = parent;
            depth = parent == null ? 0 : parent.depth + 1;
        }
    }

    /** The paths of the folders that are open in the list. Kept here to survive rotation. */
    final Set<String> expanded = new HashSet<>();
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
        for (String path : chooseListed(songsDirectlyIn.keySet())) {
            songCounts.put(path, 0);
        }
        songsDirectlyIn.forEach((folder, songs) -> {
            for (String parent : HiddenFolders.withParents(folder)) {
                songCounts.computeIfPresent(parent, (path, count) -> count + songs);
            }
        });
        Map<String, Folder> folders = new LinkedHashMap<>();
        songCounts.forEach((path, songs) -> {
            Folder parent = null;
            for (String parentPath : HiddenFolders.withParents(path)) {
                // Doesn't find the folder itself, which is added below
                parent = folders.get(parentPath);
                if (parent != null) {
                    parent.hasFolders = true;
                    break;
                }
            }
            folders.put(path, createFolder(context, path, songs, parent));
        });
        return new ArrayList<>(folders.values());
    }

    /**
     * Returns the folders with songs, the top-level ones, and the ones between them that lead to
     * several folders. The rest would only add extra steps to get to a folder.
     */
    static Set<String> chooseListed(Set<String> foldersWithSongs) {
        Map<String, Set<String>> foldersIn = new HashMap<>();
        Set<String> listed = new HashSet<>(foldersWithSongs);
        for (String folder : foldersWithSongs) {
            List<String> parents = HiddenFolders.withParents(folder);
            for (int i = 1; i < parents.size(); i++) {
                foldersIn.computeIfAbsent(parents.get(i), path -> new HashSet<>())
                        .add(parents.get(i - 1));
            }
            listed.add(parents.get(parents.size() - 1));
        }
        foldersIn.forEach((path, inside) -> {
            if (inside.size() > 1) {
                listed.add(path);
            }
        });
        return listed;
    }

    private static String sortKey(String path) {
        return path.replace('/', '\0');
    }

    private static Folder createFolder(Context context, String path, int songCount,
            @Nullable Folder parent) {
        StorageVolume volume = context.getSystemService(StorageManager.class)
                .getStorageVolume(new File(path));
        String storage = volume == null ? "" : volume.getDescription(context);
        String location = HiddenFolders.STORAGE.matcher(path).replaceFirst("");
        if (location.isEmpty()) {
            return new Folder(path, storage, context.getString(R.string.not_in_folder),
                    songCount, parent);
        }
        location = volume == null || volume.isPrimary() ? location.substring(1) : storage + location;
        return new Folder(path, location.substring(location.lastIndexOf('/') + 1), location,
                songCount, parent);
    }
}
