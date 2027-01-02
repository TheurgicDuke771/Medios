package com.amigos.android.medios;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;

import androidx.annotation.Nullable;

import com.amigos.android.medios.data.MediosContract.MediosEntry;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The music on the phone. Android keeps an index of all audio files, so there is no need to search
 * for them or open them. Needs {@link AudioPermission}.
 */
class PhoneMusicSource implements MusicSource {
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

    /** Followed by an album ID, this is the cover that Android found in the album's files. */
    private static final String COVERS = "content://media/external/audio/albumart/";

    private static final Pattern TRACK_NUMBER = Pattern.compile("^0*([1-9]\\d{0,8})(?!\\d)");

    private final ContentResolver resolver;
    private final Set<String> hiddenFolders;
    private boolean hasHiddenSongs;

    PhoneMusicSource(ContentResolver resolver, Set<String> hiddenFolders) {
        this.resolver = resolver;
        this.hiddenFolders = hiddenFolders;
    }

    @Override
    public String getId() {
        return MediosEntry.SOURCE_PHONE;
    }

    /** Whether {@link #loadSongs} left out songs because of the folders they are in. */
    boolean hasHiddenSongs() {
        return hasHiddenSongs;
    }

    @Override
    public boolean loadSongs(Consumer<List<ContentValues>> handler) {
        List<ContentValues> songs = new ArrayList<>();
        // Used to list a song once if it is saved in several folders
        Set<List<String>> found = new HashSet<>();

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
                return false;
            }
            while (cursor.moveToNext()) {
                File file = new File(cursor.getString(0));
                if (HiddenFolders.isHidden(hiddenFolders, file.getParent())) {
                    hasHiddenSongs = true;
                    continue;
                }
                // Different songs may share a title and artist, but not the exact length and size too
                // Without a title tag, the title is the file name, which ends in (1) if downloaded again
                String title = getTitle(cursor.getString(1), file);
                String artist = cursor.getString(2);
                boolean isCopy = !found.add(Arrays.asList(title.replaceFirst(" ?\\(\\d+\\)$", ""),
                        artist, cursor.getString(4), cursor.getString(5)));
                if (isCopy) {
                    continue;
                }
                String albumId = cursor.getString(6);
                ContentValues song = new ContentValues();
                song.put(MediosEntry.COLUMN_MUSIC_URI, Uri.fromFile(file).toString());
                song.put(MediosEntry.COLUMN_MUSIC_TITLE, title);
                song.put(MediosEntry.COLUMN_MUSIC_ARTIST, getName(artist));
                song.put(MediosEntry.COLUMN_MUSIC_ALBUM, getName(cursor.getString(3)));
                song.put(MediosEntry.COLUMN_MUSIC_ALBUM_ID, albumId);
                song.put(MediosEntry.COLUMN_MUSIC_ALBUM_ARTIST,
                        cursor.getColumnCount() > 8 ? getName(cursor.getString(8)) : null);
                song.put(MediosEntry.COLUMN_MUSIC_TRACK, getTrack(cursor.getString(7)));
                song.put(MediosEntry.COLUMN_MUSIC_COVER, COVERS + albumId);
                song.put(MediosEntry.COLUMN_MUSIC_DURATION, cursor.getString(4));
                songs.add(song);
            }
        }
        handler.accept(songs);
        return true;
    }

    /** Older versions of Android use the title of the file even if it is blank. */
    static String getTitle(@Nullable String title, File file) {
        boolean isBlank = title == null || title.trim().isEmpty();
        return isBlank ? file.getName().replaceFirst("(?<=.)\\.[^.]*$", "") : title;
    }

    /** Older versions of Android keep what the file says, such as 2/12 for track 2 of 12. */
    @Nullable
    static String getTrack(@Nullable String track) {
        Matcher number = TRACK_NUMBER.matcher(track == null ? "" : track);
        return number.find() ? number.group(1) : null;
    }

    /** The name of an artist or album, null if it's blank or Android doesn't know it. */
    @Nullable
    static String getName(@Nullable String name) {
        return name == null || name.trim().isEmpty() || MediaStore.UNKNOWN_STRING.equals(name)
                ? null : name;
    }
}
