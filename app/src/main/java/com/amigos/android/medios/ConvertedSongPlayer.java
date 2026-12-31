package com.amigos.android.medios;

import androidx.annotation.OptIn;
import androidx.media3.common.C;
import androidx.media3.common.ForwardingPlayer;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;

/**
 * Stops jumps just before the end of songs that the server converts. Emby reports an error if less
 * than this is left to convert, because it is done before Emby notices that it started.
 */
@OptIn(markerClass = UnstableApi.class)
class ConvertedSongPlayer extends ForwardingPlayer {
    private static final long MIN_REST_MS = 4_000;

    ConvertedSongPlayer(Player player) {
        super(player);
    }

    @Override
    public void seekTo(long positionMs) {
        super.seekTo(limit(positionMs));
    }

    @Override
    public void seekForward() {
        seekTo(getCurrentPosition() + getSeekForwardIncrement());
    }

    private long limit(long positionMs) {
        MediaItem song = getCurrentMediaItem();
        long durationMs = getDuration();
        if (song == null || song.localConfiguration == null || durationMs == C.TIME_UNSET) {
            return positionMs;
        }
        if (!EmbyMusicSource.isConverted(song.localConfiguration.uri)) {
            return Math.min(positionMs, durationMs);
        }
        // Past this point the rest has been converted already, so there is no need to stop
        long lastMs = Math.max(getCurrentPosition(), durationMs - MIN_REST_MS);
        return Math.min(positionMs, lastMs);
    }
}
