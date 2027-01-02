package com.amigos.android.medios;

import static org.junit.Assert.assertArrayEquals;

import org.junit.Test;

public class ShuffleStarterTest {
    @Test
    public void convertedSongKeepsItsPlaceWhenShuffled() {
        assertArrayEquals(new int[] {4, 0, 1, 2, 3},
                ShuffleStarter.addToOrder(new int[] {3, 0, 1, 2}, 1));
        assertArrayEquals(new int[] {3, 4, 0, 2, 1},
                ShuffleStarter.addToOrder(new int[] {3, 0, 2, 1}, 3));
        assertArrayEquals(new int[] {0, 1},
                ShuffleStarter.addToOrder(new int[] {0}, 0));
    }

    @Test
    public void startsWithCurrentSong() {
        assertArrayEquals(new int[] {2, 1, 3, 0},
                ShuffleStarter.startWith(new int[] {3, 0, 2, 1}, 2));
        assertArrayEquals(new int[] {3, 0, 2, 1},
                ShuffleStarter.startWith(new int[] {3, 0, 2, 1}, 3));
        assertArrayEquals(new int[] {0}, ShuffleStarter.startWith(new int[] {0}, 0));
    }
}
