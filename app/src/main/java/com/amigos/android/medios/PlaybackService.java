package com.amigos.android.medios;

import android.app.PendingIntent;
import android.content.Intent;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.OptIn;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.DataSpec;
import androidx.media3.datasource.DefaultDataSource;
import androidx.media3.datasource.ResolvingDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.extractor.DefaultExtractorsFactory;
import androidx.media3.session.MediaSession;
import androidx.media3.session.MediaSessionService;

import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Owns the player, so music keeps playing when the app is not on screen. Media3 runs this as a
 * foreground service during playback and shows the notification and lock screen controls.
 */
public class PlaybackService extends MediaSessionService {
    private static final long SKIP_MS = 10_000;

    private MediaSession mediaSession;

    @OptIn(markerClass = UnstableApi.class) // For the media source factory
    @Override
    public void onCreate() {
        super.onCreate();
        AudioAttributes music = new AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build();
        ExoPlayer player = new ExoPlayer.Builder(this)
                .setMediaSourceFactory(new DefaultMediaSourceFactory(new ResolvingDataSource.Factory(
                        new DefaultDataSource.Factory(this), this::findServerSong),
                        RealLengthExtractor.addTo(new DefaultExtractorsFactory())))
                .setAudioAttributes(music, /* handleAudioFocus= */ true)
                .setHandleAudioBecomingNoisy(true)
                .setWakeMode(C.WAKE_MODE_NETWORK)
                .setSeekBackIncrementMs(SKIP_MS)
                .setSeekForwardIncrementMs(SKIP_MS)
                .build();
        player.setRepeatMode(Player.REPEAT_MODE_ALL);
        player.addListener(new BrokenSongSkipper(this, player));

        PendingIntent openPlayer = PendingIntent.getActivity(this, 0,
                new Intent(this, com.amigos.android.medios.Player.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        mediaSession = new MediaSession.Builder(this, new ConvertedSongPlayer(player))
                .setSessionActivity(openPlayer)
                .setCallback(new SessionCallback())
                .build();
    }

    /** Turns an address from {@link EmbyMusicSource} into the real one. Leaves others as they are. */
    @OptIn(markerClass = UnstableApi.class)
    private DataSpec findServerSong(DataSpec song) throws IOException {
        EmbyServer server = EmbyServer.load(this);
        if (!EmbyMusicSource.SCHEME.equals(song.uri.getScheme())) {
            // The pieces of a converted song already have their real address
            return server != null && song.uri.toString().startsWith(server.url + "/")
                    ? withToken(song, server) : song;
        }
        if (server == null || !server.id.equals(song.uri.getAuthority())) {
            throw new IOException("Not signed in to the server of this song");
        }
        ServerAddress.checkSecure(server.url);
        String id = song.uri.getPathSegments().get(0);
        String url = EmbyMusicSource.isConverted(song.uri)
                ? EmbyClient.getConvertedUrl(server, id) : EmbyClient.getStreamUrl(server, id);
        return withToken(song.withUri(Uri.parse(url)), server);
    }

    @OptIn(markerClass = UnstableApi.class)
    private static DataSpec withToken(DataSpec song, EmbyServer server) {
        return song.withAdditionalHeaders(
                Collections.singletonMap(EmbyClient.TOKEN_HEADER, server.token));
    }

    /** Returns the same song, but played from another address. */
    static MediaItem withUri(MediaItem item, Uri uri) {
        return toPlayable(item.buildUpon().setRequestMetadata(
                item.requestMetadata.buildUpon().setMediaUri(uri).build()).build());
    }

    private static MediaItem toPlayable(MediaItem item) {
        Uri uri = item.requestMetadata.mediaUri;
        MediaItem.Builder playable = item.buildUpon().setUri(uri);
        if (uri != null && EmbyMusicSource.isConverted(uri) && EmbyMusicSource.getLength(uri) > 0) {
            // The pieces add up to a little more than the song
            playable.setClippingConfiguration(new MediaItem.ClippingConfiguration.Builder()
                    .setEndPositionMs(EmbyMusicSource.getLength(uri)).build());
        }
        return playable.build();
    }

    @Nullable
    @Override
    public MediaSession onGetSession(@NonNull MediaSession.ControllerInfo controllerInfo) {
        return mediaSession;
    }

    @Override
    public void onDestroy() {
        mediaSession.getPlayer().release();
        mediaSession.release();
        mediaSession = null;
        super.onDestroy();
    }

    private class SessionCallback implements MediaSession.Callback {
        /** The service has to be exported, so only this app and trusted system controllers may connect. */
        @OptIn(markerClass = UnstableApi.class) // isTrusted()
        @NonNull
        @Override
        public MediaSession.ConnectionResult onConnect(@NonNull MediaSession session,
                @NonNull MediaSession.ControllerInfo controller) {
            if (controller.getPackageName().equals(getPackageName()) || controller.isTrusted()) {
                return MediaSession.Callback.super.onConnect(session, controller);
            }
            return MediaSession.ConnectionResult.reject();
        }

        /** The playable URI is not sent between controller and session, so it is restored here. */
        @NonNull
        @Override
        public ListenableFuture<List<MediaItem>> onAddMediaItems(@NonNull MediaSession session,
                @NonNull MediaSession.ControllerInfo controller, @NonNull List<MediaItem> mediaItems) {
            List<MediaItem> playable = new ArrayList<>(mediaItems.size());
            for (MediaItem item : mediaItems) {
                playable.add(toPlayable(item));
            }
            return Futures.immediateFuture(playable);
        }
    }
}
