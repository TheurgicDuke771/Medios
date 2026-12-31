package com.amigos.android.medios;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * The Emby server that Medios is signed in to. The password is not saved, only the access token
 * that the server gave for it. Backups leave out this file, see backup_rules.xml.
 */
final class EmbyServer {
    private static final String PREF_NAME = "medios-server";
    private static final String KEY_EMBY = "emby";

    final String url;
    final String id;
    final String name;
    final String userId;
    final String userName;
    final String token;

    EmbyServer(String url, String id, String name, String userId, String userName, String token) {
        this.url = url;
        this.id = id;
        this.name = name;
        this.userId = userId;
        this.userName = userName;
        this.token = token;
    }

    /** Returns null if Medios is not signed in. */
    @Nullable
    static EmbyServer load(Context context) {
        String saved = getPreferences(context).getString(KEY_EMBY, null);
        if (saved == null) {
            return null;
        }
        try {
            JSONObject json = new JSONObject(saved);
            return new EmbyServer(json.getString("url"), json.getString("id"),
                    json.getString("name"), json.getString("userId"),
                    json.getString("userName"), json.getString("token"));
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Signs out if the server is null. */
    static void save(Context context, @Nullable EmbyServer server) {
        String saved = null;
        if (server != null) {
            try {
                saved = new JSONObject().put("url", server.url).put("id", server.id)
                        .put("name", server.name).put("userId", server.userId)
                        .put("userName", server.userName).put("token", server.token).toString();
            } catch (JSONException e) {
                throw new IllegalStateException(e);
            }
        }
        getPreferences(context).edit().putString(KEY_EMBY, saved).apply();
    }

    private static SharedPreferences getPreferences(Context context) {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    /** Tells whether songs have to be loaded again. Leaves out the token, to keep it private. */
    @NonNull
    @Override
    public String toString() {
        return userId + "@" + id + " " + url;
    }
}
