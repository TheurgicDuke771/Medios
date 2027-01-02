package com.amigos.android.medios;

import android.app.PendingIntent;
import android.content.Intent;
import android.net.Uri;
import android.view.KeyEvent;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.OptIn;
import androidx.core.app.NotificationChannelCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.app.ServiceCompat;
import androidx.core.content.IntentCompat;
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
import androidx.media3.session.DefaultMediaNotificationProvider;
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
        LastPlayed.restorePlayOrder(this, player);
        player.addListener(new ShuffleStarter(player));
        player.addListener(new BrokenSongSkipper(this, player));
        player.addListener(new Player.Listener() {
            @Override
            public void onEvents(@NonNull Player ignored, @NonNull Player.Events events) {
                if (events.containsAny(Player.EVENT_MEDIA_ITEM_TRANSITION,
                        Player.EVENT_IS_PLAYING_CHANGED, Player.EVENT_POSITION_DISCONTINUITY)) {
                    saveLastPlayed(player);
                }
                if (events.containsAny(Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED,
                        Player.EVENT_REPEAT_MODE_CHANGED)) {
                    LastPlayed.savePlayOrder(PlaybackService.this, player);
                }
            }
        });

        PendingIntent openPlayer = PendingIntent.getActivity(this, 0,
                new Intent(this, com.amigos.android.medios.Player.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        mediaSession = new MediaSession.Builder(this, new ConvertedSongPlayer(player))
                .setSessionActivity(openPlayer)
                .setCallback(new SessionCallback())
                .build();
    }

    /** Android starts the service for the buttons of a headset if the app was closed. */
    @Override
    public int onStartCommand(@Nullable Intent intent, int flags, int startId) {
        KeyEvent button = intent == null ? null : IntentCompat.getParcelableExtra(
                intent, Intent.EXTRA_KEY_EVENT, KeyEvent.class);
        if (button != null && mediaSession.getPlayer().getMediaItemCount() == 0
                && !(isPlayButton(button) && LastPlayed.load(this) != null)) {
            stopWithoutPlaying();
        } else {
            super.onStartCommand(intent, flags, startId);
        }
        // Otherwise Android starts the service again after closing the app, but without any songs.
        // Media3 doesn't go on with the last song then, if the button is for both play and pause.
        return START_NOT_STICKY;
    }

    private static boolean isPlayButton(KeyEvent button) {
        return button.getKeyCode() == KeyEvent.KEYCODE_MEDIA_PLAY
                || button.getKeyCode() == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
                || button.getKeyCode() == KeyEvent.KEYCODE_HEADSETHOOK;
    }

    /** Android closes the app with an error if the service doesn't show a notification first. */
    @OptIn(markerClass = UnstableApi.class) // For the channel that Media3 uses as well
    private void stopWithoutPlaying() {
        String channel = DefaultMediaNotificationProvider.DEFAULT_CHANNEL_ID;
        NotificationManagerCompat.from(this).createNotificationChannel(
                new NotificationChannelCompat.Builder(channel,
                        NotificationManagerCompat.IMPORTANCE_LOW)
                        .setName(getString(
                                DefaultMediaNotificationProvider.DEFAULT_CHANNEL_NAME_RESOURCE_ID))
                        .build());
        startForeground(DefaultMediaNotificationProvider.DEFAULT_NOTIFICATION_ID,
                new NotificationCompat.Builder(this, channel)
                        .setSmallIcon(R.mipmap.ic_launcher).build());
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    private void saveLastPlayed(Player player) {
        MediaItem song = player.getCurrentMediaItem();
        if (song != null) {
            // After the last song, going on from its end would play nothing
            boolean ended = player.getPlaybackState() == Player.STATE_ENDED;
            LastPlayed.saveSong(this, song, ended ? 0 : player.getCurrentPosition());
        }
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

    private static List<MediaItem> toPlayable(List<MediaItem> items) {
        List<MediaItem> playable = new ArrayList<>(items.size());
        for (MediaItem item : items) {
            playable.add(toPlayable(item));
        }
        return playable;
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
        saveLastPlayed(mediaSession.getPlayer());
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
            return Futures.immediateFuture(toPlayable(mediaItems));
        }

        /** Called for the play button of a headset if no songs are loaded. */
        @OptIn(markerClass = UnstableApi.class)
        @NonNull
        @Override
        public ListenableFuture<MediaSession.MediaItemsWithStartPosition> onPlaybackResumption(
                @NonNull MediaSession session, @NonNull MediaSession.ControllerInfo controller,
                boolean isForPlayback) {
            MediaSession.MediaItemsWithStartPosition last =
                    LastPlayed.load(PlaybackService.this);
            if (last == null) {
                return Futures.immediateFailedFuture(
                        new IllegalStateException("Nothing was played yet"));
            }
            return Futures.immediateFuture(new MediaSession.MediaItemsWithStartPosition(
                    toPlayable(last.mediaItems), last.startIndex, last.startPositionMs));
        }
    }
}
