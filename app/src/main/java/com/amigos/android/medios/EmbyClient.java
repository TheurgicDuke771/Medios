package com.amigos.android.medios;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;

import androidx.annotation.Nullable;
import androidx.annotation.WorkerThread;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.UUID;

/** Talks to an Emby server. See https://dev.emby.media/reference/RestAPI.html */
@WorkerThread
final class EmbyClient {
    private static final int CONNECT_TIMEOUT_MS = 5_000;
    private static final int READ_TIMEOUT_MS = 30_000;
    /** A large library doesn't fit in memory at once. */
    private static final int PAGE_SIZE = 1_000;

    /**
     * What Android can play. The server converts everything else. Emby calls audiobooks (m4b) mp4,
     * and mka files mkv.
     */
    private static final String PLAYABLE =
            "mp3,aac,m4a,m4b,mp4,flac,ogg,oga,opus,wav,webm,webma,mka,mkv";

    interface PageHandler {
        void onPage(JSONArray songs) throws JSONException;
    }

    /** Thrown if the user name or password is wrong. */
    static class WrongLoginException extends IOException {}

    private final String identity;

    EmbyClient(Context context) {
        identity = "MediaBrowser Client=\"Medios\", Device=\"Android\", DeviceId=\""
                + getDeviceId(context) + "\", Version=\"" + getVersion(context) + "\"";
    }

    /** Finds the server and signs in. The address may be incomplete. */
    EmbyServer signIn(String address, String userName, String password) throws IOException {
        IOException problem = new FileNotFoundException();
        for (String url : ServerAddress.getCandidates(address)) {
            try {
                JSONObject info = request(url, "/System/Info/Public", null, null);
                // Jellyfin answers in the same way, but needs a different way to sign in
                if (info.has("Id") && !info.optString("ProductName").contains("Jellyfin")) {
                    return signIn(url, info, userName, password);
                }
            } catch (WrongLoginException e) {
                throw e;
            } catch (IOException | JSONException e) {
                // The other address may work. If not, this is the most helpful problem to report.
                if (e instanceof ServerAddress.InsecureException) {
                    problem = (IOException) e;
                }
            }
        }
        throw problem;
    }

    private EmbyServer signIn(String url, JSONObject info, String userName, String password)
            throws IOException, JSONException {
        JSONObject login = new JSONObject().put("Username", userName).put("Pw", password);
        JSONObject result = request(url, "/Users/AuthenticateByName", null, login);
        JSONObject user = result.getJSONObject("User");
        return new EmbyServer(url, info.getString("Id"), info.optString("ServerName", "Emby"),
                user.getString("Id"), user.getString("Name"), result.getString("AccessToken"));
    }

    /** Makes the server forget the access token. */
    void signOut(EmbyServer server) throws IOException {
        try {
            request(server.url, "/Sessions/Logout", server.token, new JSONObject());
        } catch (JSONException e) {
            throw new IOException(e);
        }
    }

    /** Finds the songs in the libraries that the user can see. Calls the handler for each page. */
    void loadSongs(EmbyServer server, PageHandler handler) throws IOException, JSONException {
        for (int start = 0; ; start += PAGE_SIZE) {
            JSONArray songs = request(server.url, "/Users/" + server.userId + "/Items"
                    + "?Recursive=true&IncludeItemTypes=Audio&SortBy=SortName&EnableUserData=false"
                    + "&Fields=Container"
                    + "&StartIndex=" + start + "&Limit=" + PAGE_SIZE, server.token, null)
                    .getJSONArray("Items");
            handler.onPage(songs);
            if (songs.length() < PAGE_SIZE) {
                return;
            }
        }
    }

    /** Whether the server has to convert a song from {@link #loadSongs}. */
    static boolean needsConverting(JSONObject song) {
        String format = song.optString("Container");
        return !format.isEmpty() && !Arrays.asList(PLAYABLE.split(",")).contains(format);
    }

    /**
     * The address of a converted song. It is a list of short pieces (HLS), which the server converts
     * when they are needed. This makes it possible to skip to any part of the song.
     */
    static String getConvertedUrl(EmbyServer server, String songId) {
        // The server keeps the pieces of each play session apart
        String session = UUID.randomUUID().toString();
        // After a jump of up to two minutes, Emby waits until it has converted everything in between.
        // This takes much longer at a higher bit rate. MP3 is faster, but fails more often near the
        // end, see ConvertedSongPlayer.
        return server.url + "/Audio/" + songId + "/main.m3u8?DeviceId=" + session
                + "&PlaySessionId=" + session
                + "&AudioCodec=aac&AudioBitRate=256000&SegmentContainer=ts";
    }

    /** The address of the song as it is. */
    static String getStreamUrl(EmbyServer server, String songId) {
        return server.url + "/Audio/" + songId + "/universal?UserId=" + server.userId
                + "&Container=" + PLAYABLE + "&AudioCodec=mp3&TranscodingContainer=mp3"
                + "&TranscodingProtocol=http&MaxStreamingBitrate=140000000";
    }

    /** The access token is sent in this header, as addresses are more likely to end up in logs. */
    static final String TOKEN_HEADER = "X-Emby-Token";

    private JSONObject request(String server, String path, @Nullable String token,
            @Nullable JSONObject body) throws IOException, JSONException {
        ServerAddress.checkSecure(server);
        HttpURLConnection connection = (HttpURLConnection) new URL(server + path).openConnection();
        try {
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            // The password and token are only for this server
            connection.setInstanceFollowRedirects(false);
            connection.setRequestProperty("X-Emby-Authorization", identity);
            if (token != null) {
                connection.setRequestProperty(TOKEN_HEADER, token);
            }
            if (body != null) {
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                try (OutputStream output = connection.getOutputStream()) {
                    output.write(body.toString().getBytes(StandardCharsets.UTF_8));
                }
            }
            int status = connection.getResponseCode();
            if (status == HttpURLConnection.HTTP_UNAUTHORIZED) {
                throw new WrongLoginException();
            }
            if (status == HttpURLConnection.HTTP_NO_CONTENT) {
                return new JSONObject();
            }
            if (status != HttpURLConnection.HTTP_OK) {
                throw new IOException("Unexpected answer " + status);
            }
            return new JSONObject(readText(connection.getInputStream()));
        } finally {
            connection.disconnect();
        }
    }

    private static String readText(InputStream input) throws IOException {
        ByteArrayOutputStream text = new ByteArrayOutputStream();
        byte[] buffer = new byte[16 * 1024];
        int length;
        while ((length = input.read(buffer)) != -1) {
            text.write(buffer, 0, length);
        }
        return text.toString("UTF-8");
    }

    /** Emby lists its users' devices, and tells them apart by this. */
    private static String getDeviceId(Context context) {
        SharedPreferences preferences =
                context.getSharedPreferences("medios-device", Context.MODE_PRIVATE);
        String id = preferences.getString("id", null);
        if (id == null) {
            id = UUID.randomUUID().toString();
            preferences.edit().putString("id", id).apply();
        }
        return id;
    }

    private static String getVersion(Context context) {
        try {
            return context.getPackageManager()
                    .getPackageInfo(context.getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }
}
