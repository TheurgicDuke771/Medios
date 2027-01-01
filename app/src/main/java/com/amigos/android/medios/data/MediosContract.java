package com.amigos.android.medios.data;

import android.content.ContentResolver;
import android.net.Uri;
import android.provider.BaseColumns;

import androidx.annotation.Nullable;

/**
 * Created by Arijit on 15-07-2017.
 */

public final class MediosContract {
    // To prevent someone from accidentally instantiating the contract class,
    // give it an empty constructor.
    private MediosContract(){}

    /**
     * The "Content authority" is a name for the entire content provider, similar to the
     * relationship between a domain name and its website.  A convenient string to use for the
     * content authority is the package name for the app, which is guaranteed to be unique on the
     * device.
     */
    public static final String CONTENT_AUTHORITY = "com.amigos.android.medios";

    /**
     * Use CONTENT_AUTHORITY to create the base of all URI's which apps will use to contact
     * the content provider.
     */
    public static final Uri BASE_CONTENT_URI = Uri.parse("content://" + CONTENT_AUTHORITY);

    /**
     * Possible path (appended to base content URI for possible URI's)
     * For instance, content://com.example.android.medios/music/ is a valid path for
     * looking at music data. content://com.example.android.music/staff/ will fail,
     * as the ContentProvider hasn't been given any information on what to do with "staff".
     */
    public static final String PATH_MUSIC = "music";
    public static final String PATH_ARTISTS = "artists";
    public static final String PATH_ALBUMS = "albums";


    public static final class MediosEntry implements BaseColumns {
        /** All songs. Those that are both on the phone and on a server are listed once. */
        public static final Uri CONTENT_URI = Uri.withAppendedPath(BASE_CONTENT_URI, PATH_MUSIC);

        /** The MIME type of the {@link #CONTENT_URI} for a list of songs.*/
        public static final String CONTENT_LIST_TYPE =
                ContentResolver.CURSOR_DIR_BASE_TYPE + "/" + CONTENT_AUTHORITY + "/" + PATH_MUSIC;

        /** The MIME type of the {@link #CONTENT_URI} for a single song.*/
        public static final String CONTENT_ITEM_TYPE =
                ContentResolver.CURSOR_ITEM_BASE_TYPE + "/" + CONTENT_AUTHORITY + "/" + PATH_MUSIC;

        //Name of the database table
        public static final String TABLE_NAME = "music";

        //Name of the columns
        public static final String _ID = BaseColumns._ID;
        public static final String COLUMN_MUSIC_TITLE = "title";
        public static final String COLUMN_MUSIC_ALBUM = "album";
        /** The source's ID for the album, as different albums can have the same name. */
        public static final String COLUMN_MUSIC_ALBUM_ID = "album_id";
        public static final String COLUMN_MUSIC_ALBUM_ARTIST = "album_artist";
        /** The track number, plus 1000 times the disc number if there is one. */
        public static final String COLUMN_MUSIC_TRACK = "track";
        /** Where to play the song from, such as the address of a file on the phone. */
        public static final String COLUMN_MUSIC_URI = "uri";
        /** The place that the song comes from, such as {@link #SOURCE_PHONE}. */
        public static final String COLUMN_MUSIC_SOURCE = "source";
        /** Where to load the album cover from. It may turn out not to exist. */
        public static final String COLUMN_MUSIC_COVER = "cover";
        public static final String COLUMN_MUSIC_ARTIST = "artist";
        public static final String COLUMN_MUSIC_GENRE = "genre";
        public static final String COLUMN_MUSIC_YEAR = "year";
        /** In milliseconds. */
        public static final String COLUMN_MUSIC_DURATION = "duration";
        /** The same for the same song, see {@link SongMatcher}. */
        static final String COLUMN_MUSIC_MATCH_KEY = "match_key";
        /** The ID of the same song on the phone, or null. Only used for songs on a server. */
        static final String COLUMN_MUSIC_COPY_OF = "copy_of";

        /** The {@link #COLUMN_MUSIC_SOURCE} of files on the phone. */
        public static final String SOURCE_PHONE = "phone";

        /** A to Z in the phone's language, ignoring case. Songs with the same title go by artist. */
        static final String SORT_ORDER = COLUMN_MUSIC_TITLE + " COLLATE LOCALIZED, "
                + COLUMN_MUSIC_ARTIST + " COLLATE LOCALIZED, " + _ID;

        /** The order of the songs on the album. Songs without a track number go last, A to Z. */
        static final String ALBUM_SORT_ORDER = COLUMN_MUSIC_TRACK + " IS NULL, "
                + COLUMN_MUSIC_TRACK + ", " + SORT_ORDER;

        /** Added to {@link #CONTENT_URI} to get one artist's songs. Empty for unknown artists. */
        static final String PARAM_ARTIST = "artist";

        /** Added to {@link #CONTENT_URI} to get the songs of one source. */
        static final String PARAM_SOURCE = "source";

        /** Added to {@link #CONTENT_URI} to get one album's songs, by album ID. */
        static final String PARAM_ALBUM = "album";

        /** The URI for one artist's songs, or for the songs without an artist if it is null. */
        public static Uri songsByArtist(@Nullable String artist) {
            return CONTENT_URI.buildUpon()
                    .appendQueryParameter(PARAM_ARTIST, artist == null ? "" : artist)
                    .build();
        }

        /** The URI for everything from one source, even if the songs are on the phone as well. */
        public static Uri songsBySource(String source) {
            return CONTENT_URI.buildUpon()
                    .appendQueryParameter(PARAM_SOURCE, source)
                    .build();
        }

        /**
         * The URI for one album's songs, which are in track order. If it's an album on a server, it
         * has the phone's copy of the songs that are on the phone as well.
         */
        public static Uri songsByAlbum(String albumId) {
            return CONTENT_URI.buildUpon()
                    .appendQueryParameter(PARAM_ALBUM, albumId)
                    .build();
        }
    }

    /** The artists of all songs. The artist is null for songs without one. */
    public static final class ArtistEntry implements BaseColumns {
        public static final Uri CONTENT_URI = Uri.withAppendedPath(BASE_CONTENT_URI, PATH_ARTISTS);

        /** The MIME type of the {@link #CONTENT_URI} for a list of artists.*/
        public static final String CONTENT_LIST_TYPE =
                ContentResolver.CURSOR_DIR_BASE_TYPE + "/" + CONTENT_AUTHORITY + "/" + PATH_ARTISTS;

        public static final String COLUMN_SONG_COUNT = "song_count";
    }

    /** The albums of all songs, from A to Z. */
    public static final class AlbumEntry implements BaseColumns {
        public static final Uri CONTENT_URI = Uri.withAppendedPath(BASE_CONTENT_URI, PATH_ALBUMS);

        /** The MIME type of the {@link #CONTENT_URI} for a list of albums.*/
        public static final String CONTENT_LIST_TYPE =
                ContentResolver.CURSOR_DIR_BASE_TYPE + "/" + CONTENT_AUTHORITY + "/" + PATH_ALBUMS;

        /** The artist of the album, or null if it is unknown or there is no main artist. */
        public static final String COLUMN_ARTIST = "main_artist";

        /** The number of different artists on the album's songs. */
        public static final String COLUMN_ARTIST_COUNT = "artist_count";
    }
}
