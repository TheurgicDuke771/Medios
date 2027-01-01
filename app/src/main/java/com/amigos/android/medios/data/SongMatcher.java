package com.amigos.android.medios.data;

import androidx.annotation.Nullable;

import java.text.Normalizer;
import java.util.Locale;

/** Recognizes the same song if its title and artist are written differently. */
final class SongMatcher {
    private static final String FEATURING = "(feat|ft|featuring)\\b.*";

    private SongMatcher() {}

    /** Returns a text that is the same for the same song, or null if the artist is unknown. */
    @Nullable
    static String getKey(@Nullable String title, @Nullable String artist) {
        if (title == null || artist == null || artist.equals("<unknown>")) {
            return null;
        }
        // Some have guests in the title, others list them as artists. Only the first artist counts.
        String song = simplify(title.replaceFirst("(?i)[(\\[ ]" + FEATURING, ""));
        String mainArtist = simplify(artist.replaceFirst("(?i) " + FEATURING, "")
                .replaceFirst("(?<=.)[;,/].*", ""));
        return song.isEmpty() || mainArtist.isEmpty() ? null : song + "/" + mainArtist;
    }

    /** Ignores case, accents, spaces and punctuation, unless there is nothing else. */
    private static String simplify(String text) {
        String simple = Normalizer.normalize(text, Normalizer.Form.NFKD)
                .toLowerCase(Locale.ROOT)
                .replace("&", "and")
                .replaceAll("[^\\p{L}\\p{N}\\p{Mc}]", "");
        return simple.isEmpty() ? text.trim() : simple;
    }
}
