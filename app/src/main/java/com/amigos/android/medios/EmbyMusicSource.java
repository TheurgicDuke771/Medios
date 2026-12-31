package com.amigos.android.medios;

import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.text.TextUtils;
import android.util.Log;

import androidx.annotation.Nullable;

import com.amigos.android.medios.data.MediosContract.MediosEntry;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** The songs on an Emby server. */
class EmbyMusicSource implements MusicSource {
    /**
     * Songs are saved as emby://server ID/song ID. {@link PlaybackService} gets the real address
     * when it plays one, so that the song list has no access token and stays valid if it changes.
     */
    static final String SCHEME = "emby";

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

    @Nullable
    @Override
    public List<ContentValues> loadSongs() {
        List<ContentValues> songs = new ArrayList<>();
        try {
            new EmbyClient(context).loadSongs(server, song -> songs.add(toContentValues(song)));
        } catch (IOException | JSONException e) {
            // Away from home, for example
            Log.w(EmbyMusicSource.class.getSimpleName(), "Could not get songs from server", e);
            return null;
        }
        return songs;
    }

    private ContentValues toContentValues(JSONObject song) throws JSONException {
        String id = song.getString("Id");
        String albumId = getText(song, "AlbumId");
        ContentValues values = new ContentValues();
        values.put(MediosEntry.COLUMN_MUSIC_URI, new Uri.Builder().scheme(SCHEME)
                .authority(server.id).appendPath(id).toString());
        values.put(MediosEntry.COLUMN_MUSIC_TITLE, song.optString("Name"));
        values.put(MediosEntry.COLUMN_MUSIC_ARTIST, getArtists(song));
        values.put(MediosEntry.COLUMN_MUSIC_ALBUM, getText(song, "Album"));
        values.put(MediosEntry.COLUMN_MUSIC_ALBUM_ID,
                albumId == null ? null : getId() + ":" + albumId);
        values.put(MediosEntry.COLUMN_MUSIC_ALBUM_ARTIST, getText(song, "AlbumArtist"));
        values.put(MediosEntry.COLUMN_MUSIC_TRACK, getTrack(song));
        values.put(MediosEntry.COLUMN_MUSIC_COVER, getCover(song, id, albumId));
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
