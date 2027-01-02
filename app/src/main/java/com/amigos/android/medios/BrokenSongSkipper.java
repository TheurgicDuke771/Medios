package com.amigos.android.medios;

import android.content.Context;
import android.net.Uri;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.OptIn;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.Timeline;
import androidx.media3.common.Tracks;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.HttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.ShuffleOrder;
import androidx.media3.exoplayer.upstream.Loader;

import java.io.EOFException;

/**
 * Goes on with the next song if one can't be played, such as a damaged file. If this phone just
 * doesn't know the format of a song from a server, the server converts it instead.
 */
class BrokenSongSkipper implements Player.Listener {
    /** The list starts over at its end, so this would never stop if all the songs are broken. */
    private static final int MAX_SKIPS = 10;

    private final Context context;
    private final ExoPlayer player;
    private int skips;
    private Toast message;

    BrokenSongSkipper(Context context, ExoPlayer player) {
        this.context = context;
        this.player = player;
    }

    @Override
    public void onMediaItemTransition(@Nullable MediaItem song, int reason) {
        if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO
                || reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED) {
            skips = 0;
        }
    }

    @Override
    public void onPlayerError(@NonNull PlaybackException error) {
        if (isFormatProblem(error.errorCode) && playConverted()) {
            player.prepare();
            return;
        }
        showMessage(player.getCurrentMediaItem());
        if (isSongBroken(error.errorCode, error.getCause()) && skip()) {
            player.prepare();
        }
    }

    /** The player doesn't report an error if it can't decode a song. It plays silence instead. */
    @Override
    public void onTracksChanged(@NonNull Tracks ignored) {
        // Not the given ones, as they are from the song before if it was just skipped
        Tracks tracks = player.getCurrentTracks();
        MediaItem song = player.getCurrentMediaItem();
        if (song == null || tracks.isEmpty() || tracks.isTypeSelected(C.TRACK_TYPE_AUDIO)) {
            return;
        }
        if (playConverted()) {
            return;
        }
        showMessage(song);
        if (!skip()) {
            player.stop();
        }
    }

    /** Returns false if the song isn't from a server, or is converted already. */
    private boolean playConverted() {
        MediaItem song = player.getCurrentMediaItem();
        Uri uri = song == null ? null : song.requestMetadata.mediaUri;
        if (uri == null || !EmbyMusicSource.canConvert(uri)) {
            return false;
        }
        playInstead(PlaybackService.withUri(song,
                EmbyMusicSource.toConverted(uri, player.getDuration())));
        return true;
    }

    /** Doesn't replace the song in place, as the player could go on with another one then. */
    @OptIn(markerClass = UnstableApi.class) // For the shuffle order
    private void playInstead(MediaItem song) {
        int index = player.getCurrentMediaItemIndex();
        long position = player.getCurrentPosition();
        int[] order = getShuffleOrder(player.getCurrentTimeline());
        player.addMediaItem(index + 1, song);
        // Otherwise it gets a random place, and the songs in between are left out or played again
        player.setShuffleOrder(new ShuffleOrder.DefaultShuffleOrder(
                addToShuffleOrder(order, index), System.nanoTime()));
        player.seekTo(index + 1, position);
        player.removeMediaItem(index);
    }

    private static int[] getShuffleOrder(Timeline playlist) {
        int[] order = new int[playlist.getWindowCount()];
        int index = playlist.getFirstWindowIndex(true);
        for (int i = 0; i < order.length; i++) {
            order[i] = index;
            index = playlist.getNextWindowIndex(index, Player.REPEAT_MODE_OFF, true);
        }
        return order;
    }

    /** Returns the order after adding a song behind the one at the index, also when shuffled. */
    static int[] addToShuffleOrder(int[] order, int index) {
        int[] result = new int[order.length + 1];
        int length = 0;
        for (int song : order) {
            result[length++] = song > index ? song + 1 : song;
            if (song == index) {
                result[length++] = index + 1;
            }
        }
        return result;
    }

    /** Returns false if there is no other song to go on with. */
    private boolean skip() {
        if (player.getMediaItemCount() < 2 || skips >= MAX_SKIPS) {
            return false;
        }
        skips++;
        player.seekToNextMediaItem();
        return true;
    }

    private void showMessage(@Nullable MediaItem song) {
        CharSequence title = song == null ? null : song.mediaMetadata.title;
        if (message != null) {
            // Messages are shown one after the other, which takes long if several songs are broken
            message.cancel();
        }
        message = Toast.makeText(context, title == null ? context.getString(R.string.playback_error)
                : context.getString(R.string.song_playback_error, title), Toast.LENGTH_SHORT);
        message.show();
    }

    /** Whether the phone got the song, but can't read or decode it. */
    static boolean isFormatProblem(int errorCode) {
        switch (errorCode) {
            case PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED:
            case PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED:
            case PlaybackException.ERROR_CODE_DECODER_INIT_FAILED:
            case PlaybackException.ERROR_CODE_DECODING_FAILED:
            case PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES:
            case PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED:
                return true;
            default:
                return false;
        }
    }

    /** Returns false if other songs would fail too, such as when the server is out of reach. */
    @OptIn(markerClass = UnstableApi.class) // For UnexpectedLoaderException
    static boolean isSongBroken(int errorCode, @Nullable Throwable cause) {
        switch (errorCode) {
            case PlaybackException.ERROR_CODE_IO_UNSPECIFIED:
                // The song ends too early, or the player crashed while reading it
                return cause instanceof EOFException
                        || cause instanceof Loader.UnexpectedLoaderException;
            case PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS:
                return !(cause instanceof HttpDataSource.InvalidResponseCodeException)
                        || isSongBroken(
                                ((HttpDataSource.InvalidResponseCodeException) cause).responseCode);
            case PlaybackException.ERROR_CODE_UNSPECIFIED:
            case PlaybackException.ERROR_CODE_FAILED_RUNTIME_CHECK:
            case PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE:
            case PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND:
            case PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE:
            case PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED:
            case PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED:
            case PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED:
            case PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED:
            case PlaybackException.ERROR_CODE_DECODER_INIT_FAILED:
            case PlaybackException.ERROR_CODE_DECODING_FAILED:
            case PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES:
            case PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED:
                return true;
            default:
                return false;
        }
    }

    /** Returns false if the server refuses the sign-in or is not ready, and not just this song. */
    static boolean isSongBroken(int httpStatus) {
        return httpStatus != 401 && httpStatus != 403
                && httpStatus != 502 && httpStatus != 503 && httpStatus != 504;
    }
}
