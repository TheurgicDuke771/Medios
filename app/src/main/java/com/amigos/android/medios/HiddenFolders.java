package com.amigos.android.medios;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Environment;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The folders that were deselected in {@link FoldersActivity}, by path. */
final class HiddenFolders {
    private static final String PREF_NAME = "medios-folders";
    private static final String KEY_HIDDEN = "hidden";

    /** The phone's storage is /storage/emulated/0, and an SD card is like /storage/1234-ABCD. */
    static final Pattern STORAGE = Pattern.compile("^/storage/(emulated/\\d+|[^/]+)");

    private HiddenFolders() {}

    static Set<String> load(Context context) {
        // Other apps keep their media in the Android folder, such as audio received in WhatsApp.
        // Most of it isn't music, so it is hidden until someone selects it.
        Set<String> atFirst = Collections.singleton(
                new File(Environment.getExternalStorageDirectory(), "Android").getPath());
        // The returned set must not be changed, so copy it
        return new HashSet<>(getPreferences(context).getStringSet(KEY_HIDDEN, atFirst));
    }

    static void save(Context context, Set<String> hidden) {
        getPreferences(context).edit().putStringSet(KEY_HIDDEN, new HashSet<>(hidden)).apply();
    }

    private static SharedPreferences getPreferences(Context context) {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    /** Whether the songs in this folder are hidden, because of it or a folder it is in. */
    static boolean isHidden(Set<String> hidden, String folder) {
        return !Collections.disjoint(hidden, withParents(folder));
    }

    /** Shows all songs in this folder, by also showing the folders inside it. */
    static void show(Set<String> hidden, String folder) {
        hidden.remove(folder);
        hidden.removeIf(other -> isInsideHidden(Collections.singleton(folder), other));
    }

    /** Whether this folder is in a hidden one, at any depth. */
    static boolean isInsideHidden(Set<String> hidden, String folder) {
        List<String> folders = withParents(folder);
        return !Collections.disjoint(hidden, folders.subList(1, folders.size()));
    }

    /**
     * Returns the folder and all folders it is in, up to the top-level one, such as Music. That
     * leaves out the storage itself: hiding it only hides the songs that are not in any folder.
     */
    static List<String> withParents(String folder) {
        Matcher storage = STORAGE.matcher(folder);
        int storageEnd = storage.find() ? storage.end() : 0;
        List<String> folders = new ArrayList<>();
        folders.add(folder);
        for (int slash = folder.lastIndexOf('/'); slash > storageEnd;
                slash = folder.lastIndexOf('/', slash - 1)) {
            folders.add(folder.substring(0, slash));
        }
        return folders;
    }
}
