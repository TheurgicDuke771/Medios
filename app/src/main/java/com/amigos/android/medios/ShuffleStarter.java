package com.amigos.android.medios;

import androidx.annotation.Nullable;
import androidx.annotation.OptIn;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.common.Timeline;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.ShuffleOrder.DefaultShuffleOrder;

/**
 * Makes the random order start with the current song. Media3 gives it any place, so the songs before
 * it would never be played if repeat is off.
 */
class ShuffleStarter implements Player.Listener {
    private final ExoPlayer player;

    ShuffleStarter(ExoPlayer player) {
        this.player = player;
    }

    @Override
    public void onMediaItemTransition(@Nullable MediaItem song, int reason) {
        // Another list
        if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED
                && player.getShuffleModeEnabled()) {
            startWithCurrentSong();
        }
    }

    @Override
    public void onShuffleModeEnabledChanged(boolean shuffled) {
        if (shuffled) {
            startWithCurrentSong();
        }
    }

    private void startWithCurrentSong() {
        if (player.getMediaItemCount() > 1) {
            setOrder(player, startWith(getOrder(player.getCurrentTimeline()),
                    player.getCurrentMediaItemIndex()));
        }
    }

    @OptIn(markerClass = UnstableApi.class)
    static void setOrder(ExoPlayer player, int[] order) {
        player.setShuffleOrder(new DefaultShuffleOrder(order, System.nanoTime()));
    }

    static int[] getOrder(Timeline playlist) {
        int[] order = new int[playlist.getWindowCount()];
        int index = playlist.getFirstWindowIndex(true);
        for (int i = 0; i < order.length; i++) {
            order[i] = index;
            index = playlist.getNextWindowIndex(index, Player.REPEAT_MODE_OFF, true);
        }
        return order;
    }

    /** Returns the same order, but those before the given song come after all others. */
    static int[] startWith(int[] order, int song) {
        int start = 0;
        while (order[start] != song) {
            start++;
        }
        int[] result = new int[order.length];
        for (int i = 0; i < order.length; i++) {
            result[i] = order[(start + i) % order.length];
        }
        return result;
    }

    /** Returns the order after adding a song behind the one at the index, also when shuffled. */
    static int[] addToOrder(int[] order, int index) {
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
}
