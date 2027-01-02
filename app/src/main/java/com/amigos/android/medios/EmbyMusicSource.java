package com.amigos.android.medios;

import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.text.TextUtils;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.media3.common.C;

import com.amigos.android.medios.data.MediosContract.MediosEntry;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** The songs on an Emby server. */
class EmbyMusicSource implements MusicSource {
    /**
     * Songs are saved as emby://server ID/song ID. {@link PlaybackService} gets the real address
     * when it plays one, so that the song list has no access token and stays valid if it changes.
     */
    static final String SCHEME = "emby";
    /**
     * Converted songs are saved as emby://server ID/song ID/main.m3u8?length=milliseconds. The
     * player recognizes the type by this name.
     */
    private static final String CONVERTED = "main.m3u8";
    private static final String LENGTH = "length";
    private static final int TICKS_PER_MS = 10_000;

    private final Context context;
    private final EmbyServer server;

    EmbyMusicSource(Context context, EmbyServer server) {
        this.context = context;
        this.server = server;
    }

    @Override
    public String getId() {
        return SCHEME + ":" + server.id;
    }

    @Override
    public boolean loadSongs(Consumer<List<ContentValues>> handler) {
        try {
            new EmbyClient(context).loadSongs(server, page -> {
                List<ContentValues> songs = new ArrayList<>();
                for (int i = 0; i < page.length(); i++) {
                    songs.add(toContentValues(page.getJSONObject(i)));
                }
                handler.accept(songs);
            });
        } catch (IOException | JSONException e) {
            // Away from home, for example
            Log.w(EmbyMusicSource.class.getSimpleName(), "Could not get songs from server", e);
            return false;
        }
        return true;
    }

    static boolean isConverted(Uri song) {
        return SCHEME.equals(song.getScheme()) && CONVERTED.equals(song.getLastPathSegment());
    }

    /** Whether this is a song from a server that is played as it is. */
    static boolean canConvert(Uri song) {
        return SCHEME.equals(song.getScheme()) && !isConverted(song);
    }

    /** Returns the same song, but converted by the server. */
    static Uri toConverted(Uri song, long durationMs) {
        Uri.Builder uri = song.buildUpon().appendPath(CONVERTED);
        if (durationMs != C.TIME_UNSET) {
            uri.appendQueryParameter(LENGTH, String.valueOf(durationMs));
        }
        return uri.build();
    }

    /** Returns the exact length of a converted song in milliseconds, or 0 if it is unknown. */
    static long getLength(Uri convertedSong) {
        String length = convertedSong.getQueryParameter(LENGTH);
        return length == null ? 0 : Long.parseLong(length);
    }

    /** Returns the exact length in milliseconds, or null if it is unknown. */
    @Nullable
    private static String getDuration(JSONObject song) {
        long ticks = song.optLong("RunTimeTicks");
        return ticks == 0 ? null : String.valueOf(ticks / TICKS_PER_MS);
    }

    private Uri getUri(JSONObject song, String id) {
        Uri.Builder uri = new Uri.Builder().scheme(SCHEME).authority(server.id).appendPath(id);
        if (EmbyClient.needsConverting(song)) {
            uri.appendPath(CONVERTED);
            String duration = getDuration(song);
            if (duration != null) {
                uri.appendQueryParameter(LENGTH, duration);
            }
        }
        return uri.build();
    }

    private ContentValues toContentValues(JSONObject song) throws JSONException {
        String id = song.getString("Id");
        String albumId = getText(song, "AlbumId");
        ContentValues values = new ContentValues();
        values.put(MediosEntry.COLUMN_MUSIC_URI, getUri(song, id).toString());
        values.put(MediosEntry.COLUMN_MUSIC_TITLE, song.optString("Name"));
        values.put(MediosEntry.COLUMN_MUSIC_ARTIST, getArtists(song));
        values.put(MediosEntry.COLUMN_MUSIC_ALBUM, getText(song, "Album"));
        values.put(MediosEntry.COLUMN_MUSIC_ALBUM_ID,
                albumId == null ? null : getId() + ":" + albumId);
        values.put(MediosEntry.COLUMN_MUSIC_ALBUM_ARTIST, getText(song, "AlbumArtist"));
        values.put(MediosEntry.COLUMN_MUSIC_TRACK, getTrack(song));
        values.put(MediosEntry.COLUMN_MUSIC_COVER, getCover(song, id, albumId));
        values.put(MediosEntry.COLUMN_MUSIC_DURATION, getDuration(song));
        return values;
    }

    @Nullable
    private static String getArtists(JSONObject song) throws JSONException {
        JSONArray artists = song.optJSONArray("Artists");
        if (artists == null || artists.length() == 0) {
            return null;
        }
        List<String> names = new ArrayList<>();
        for (int i = 0; i < artists.length(); i++) {
            names.add(artists.getString(i));
        }
        return TextUtils.join(", ", names);
    }

    /** Uses the same numbers as Android, see {@link MediosEntry#COLUMN_MUSIC_TRACK}. */
    @Nullable
    private static String getTrack(JSONObject song) {
        return song.isNull("IndexNumber") ? null : String.valueOf(
                1000 * song.optInt("ParentIndexNumber") + song.optInt("IndexNumber"));
    }

    /** Returns null if there is no cover. The tag changes if the cover does. */
    @Nullable
    private String getCover(JSONObject song, String songId, @Nullable String albumId) {
        String itemId = albumId;
        String tag = getText(song, "AlbumPrimaryImageTag");
        if (tag == null) {
            itemId = songId;
            JSONObject tags = song.optJSONObject("ImageTags");
            tag = tags == null ? null : getText(tags, "Primary");
        }
        return tag == null ? null : server.url + "/Items/" + itemId + "/Images/Primary"
                + "?maxWidth=600&tag=" + Uri.encode(tag);
    }

    @Nullable
    private static String getText(JSONObject json, String name) {
        return json.isNull(name) ? null : json.optString(name);
    }
}
