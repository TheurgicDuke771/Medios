package com.amigos.android.medios;

import android.content.Context;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.OptIn;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.HttpDataSource;
import androidx.media3.exoplayer.upstream.Loader;

import java.io.EOFException;

/** Goes on with the next song if one can't be played, such as a damaged file. */
class BrokenSongSkipper implements Player.Listener {
    /** The list starts over at its end, so this would never stop if all the songs are broken. */
    private static final int MAX_SKIPS = 10;

    private final Context context;
    private final Player player;
    private int skips;
    private Toast message;

    BrokenSongSkipper(Context context, Player player) {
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
        showMessage(player.getCurrentMediaItem());
        if (isSongBroken(error.errorCode, error.getCause())
                && player.getMediaItemCount() > 1 && skips < MAX_SKIPS) {
            skips++;
            player.seekToNextMediaItem();
            player.prepare();
        }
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
