package com.amigos.android.medios.data;

import android.content.ContentProvider;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.UriMatcher;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import android.util.Log;

import com.amigos.android.medios.data.MediosContract.*;

/**
 * Created by Arijit on 15-07-2017.
 */

public class MediosProvider extends ContentProvider {

    /** URI matcher code for the content URI for the music table */
    private static final int MUSIC = 100;

    /** URI matcher code for the content URI for a single row in the music table */
    private static final int MUSIC_ID = 101;

    /** URI matcher code for the content URI for the list of artists */
    private static final int ARTISTS = 102;

    /** URI matcher code for the content URI for the list of albums */
    private static final int ALBUMS = 103;

    /**
     * UriMatcher object to match a content URI to a corresponding code.
     * The input passed into the constructor represents the code to return for the root URI.
     * It's common to use NO_MATCH as the input for this case.
     */
    private static final UriMatcher sUriMatcher = new UriMatcher(UriMatcher.NO_MATCH);

    // Static initializer. This is run the first time anything is called from this class.
    static {
        // The calls to addURI() go here, for all of the content URI patterns that the provider
        // should recognize. All paths added to the UriMatcher have a corresponding code to return
        // when a match is found.

        // The content URI of the form "content://com.example.android.medios/music" will map to the
        // integer code {@link #MUSIC}. This URI is used to provide access to MULTIPLE rows
        // of the music table.
        sUriMatcher.addURI(MediosContract.CONTENT_AUTHORITY, MediosContract.PATH_MUSIC, MUSIC);

        // The content URI of the form "content://com.example.android.medios/music/#" will map to the
        // integer code {@link #MUSIC_ID}. This URI is used to provide access to ONE single row of the music table.
        // In this case, the "#" wildcard is used where "#" can be substituted for an integer.
        sUriMatcher.addURI(MediosContract.CONTENT_AUTHORITY, MediosContract.PATH_MUSIC + "/#", MUSIC_ID);

        sUriMatcher.addURI(MediosContract.CONTENT_AUTHORITY, MediosContract.PATH_ARTISTS, ARTISTS);

        sUriMatcher.addURI(MediosContract.CONTENT_AUTHORITY, MediosContract.PATH_ALBUMS, ALBUMS);
    }


    /**
     * The album artist, if the files have one. If not, it's the artist of more than half of the
     * songs, as some may have guests ("Artist feat. Guest").
     */
    private static final String MAIN_ARTIST = "IFNULL(MAX(" + MediosEntry.COLUMN_MUSIC_ALBUM_ARTIST
            + "), (SELECT song.artist FROM music AS song"
            + " WHERE song.album_id = music.album_id AND song.artist IS NOT NULL"
            + " GROUP BY song.artist COLLATE NOCASE"
            + " HAVING COUNT(*) * 2 > (SELECT COUNT(other.artist) FROM music AS other"
            + " WHERE other.album_id = music.album_id)))";

    /** Database helper object */
    private MediosDbHelper mDbHelper;

    @Override
    public boolean onCreate() {
        mDbHelper = new MediosDbHelper(getContext());
        return false;
    }

    @Nullable
    @Override
    public Cursor query(@NonNull Uri uri, @Nullable String[] projection, @Nullable String selection, @Nullable String[] selectionArgs, @Nullable String sortOrder) {
        // Get readable database
        SQLiteDatabase database = mDbHelper.getReadableDatabase();

        // This cursor will hold the result of the query
        Cursor cursor;

        // Figure out if the URI matcher can match the URI to a specific code
        int match = sUriMatcher.match(uri);
        switch (match){
            case MUSIC:
                String artist = uri.getQueryParameter(MediosEntry.PARAM_ARTIST);
                if (artist != null) {
                    boolean unknown = artist.isEmpty();
                    selection = MediosEntry.COLUMN_MUSIC_ARTIST
                            + (unknown ? " IS NULL" : " = ? COLLATE NOCASE");
                    selectionArgs = unknown ? null : new String[] { artist };
                }
                String album = uri.getQueryParameter(MediosEntry.PARAM_ALBUM);
                if (album != null) {
                    selection = MediosEntry.COLUMN_MUSIC_ALBUM_ID + " = ?";
                    selectionArgs = new String[] { album };
                }
                if (sortOrder == null) {
                    sortOrder = album != null ? MediosEntry.ALBUM_SORT_ORDER : MediosEntry.SORT_ORDER;
                }
                //Query the table directly with the given projection, selection, selection arguments, and sort order.
                // The cursor could contain multiple rows of the music table.
                cursor = database.query(
                        MediosEntry.TABLE_NAME,
                        projection,
                        selection,
                        selectionArgs,
                        null,
                        null,
                        sortOrder);
                break;

            case MUSIC_ID:
                //To query a specific row of the table. "?" represent the value of where clause.
                selection = MediosEntry._ID + "=?";
                selectionArgs = new String[] { String.valueOf(ContentUris.parseId(uri)) };

                // This will perform a query on the music table where the _id equals #(any integer value)
                // to return a Cursor containing that row of the table.
                cursor = database.query(
                        MediosEntry.TABLE_NAME,
                        projection,
                        selection,
                        selectionArgs,
                        null,
                        null,
                        sortOrder);
                break;

            case ARTISTS:
                // Unknown artists go last
                cursor = database.query(
                        MediosEntry.TABLE_NAME,
                        new String[] {
                                "MIN(" + MediosEntry._ID + ") AS " + MediosEntry._ID,
                                MediosEntry.COLUMN_MUSIC_ARTIST,
                                "COUNT(*) AS " + ArtistEntry.COLUMN_SONG_COUNT
                        },
                        null,
                        null,
                        MediosEntry.COLUMN_MUSIC_ARTIST + " COLLATE NOCASE",
                        null,
                        MediosEntry.COLUMN_MUSIC_ARTIST + " IS NULL, "
                                + MediosEntry.COLUMN_MUSIC_ARTIST + " COLLATE LOCALIZED");
                break;

            case ALBUMS:
                cursor = database.query(
                        MediosEntry.TABLE_NAME,
                        new String[] {
                                "MIN(" + MediosEntry._ID + ") AS " + MediosEntry._ID,
                                MediosEntry.COLUMN_MUSIC_ALBUM_ID,
                                MediosEntry.COLUMN_MUSIC_ALBUM,
                                "MIN(" + MediosEntry.COLUMN_MUSIC_COVER + ") AS "
                                        + MediosEntry.COLUMN_MUSIC_COVER,
                                MAIN_ARTIST + " AS " + AlbumEntry.COLUMN_ARTIST,
                                "COUNT(DISTINCT " + MediosEntry.COLUMN_MUSIC_ARTIST
                                        + " COLLATE NOCASE) AS " + AlbumEntry.COLUMN_ARTIST_COUNT
                        },
                        MediosEntry.COLUMN_MUSIC_ALBUM_ID + " IS NOT NULL",
                        null,
                        MediosEntry.COLUMN_MUSIC_ALBUM_ID,
                        null,
                        // Unknown albums go last
                        MediosEntry.COLUMN_MUSIC_ALBUM + " IS NULL, "
                                + MediosEntry.COLUMN_MUSIC_ALBUM + " COLLATE LOCALIZED, "
                                + AlbumEntry.COLUMN_ARTIST + " COLLATE LOCALIZED");
                break;

            default:
                throw new IllegalArgumentException("Cannot query unknown URI " + uri);
        }
        // Everything is read from the music table, so update the Cursor when any song changes.
        cursor.setNotificationUri(getContext().getContentResolver(), MediosEntry.CONTENT_URI);
        return cursor;
    }

    @Nullable
    @Override
    public Uri insert(@NonNull Uri uri, @Nullable ContentValues contentValues) {
        final int match = sUriMatcher.match(uri);
        switch (match){
            case MUSIC:
                return insertSong(uri, contentValues);
            default:
                throw new IllegalArgumentException("Insertion is not supported for " + uri);
        }
    }

    private Uri insertSong(Uri uri, ContentValues values) {

        // Check that the name is not null
        String name = values.getAsString(MediosEntry.COLUMN_MUSIC_TITLE);
        if (name == null) {
            throw new IllegalArgumentException("Song requires a name");
        }

        // Get writable database
        SQLiteDatabase database = mDbHelper.getWritableDatabase();

        // Insert the new song with the given values
        long id = database.insert(MediosEntry.TABLE_NAME, null, values);
        if (id == -1) {
            Log.e(MediosProvider.class.getSimpleName(), "Failed to insert row for " + uri);
            return null;
        }

        // Notify all listeners that the data has changed for the medios content URI
        getContext().getContentResolver().notifyChange(uri, null);

        // return the new URI with the ID appended to the end of it
        return ContentUris.withAppendedId(uri, id);
    }

    /** Adds all the songs in one transaction, which is much faster than one at a time. */
    @Override
    public int bulkInsert(@NonNull Uri uri, @NonNull ContentValues[] songs) {
        if (sUriMatcher.match(uri) != MUSIC) {
            throw new IllegalArgumentException("Insertion is not supported for " + uri);
        }
        SQLiteDatabase database = mDbHelper.getWritableDatabase();
        int added = 0;
        database.beginTransaction();
        try {
            for (ContentValues song : songs) {
                if (database.insert(MediosEntry.TABLE_NAME, null, song) != -1) {
                    added++;
                }
            }
            database.setTransactionSuccessful();
        } finally {
            database.endTransaction();
        }
        if (added > 0) {
            getContext().getContentResolver().notifyChange(uri, null);
        }
        return added;
    }

    @Nullable
    @Override
    public String getType(@NonNull Uri uri) {
        final int match = sUriMatcher.match(uri);
        switch (match){
            case MUSIC:
                return MediosEntry.CONTENT_LIST_TYPE;
            case MUSIC_ID:
                return MediosEntry.CONTENT_ITEM_TYPE;
            case ARTISTS:
                return ArtistEntry.CONTENT_LIST_TYPE;
            case ALBUMS:
                return AlbumEntry.CONTENT_LIST_TYPE;
            default:
                throw new IllegalStateException("Unknown URI " + uri + " with match " + match);
        }
    }

    @Override
    public int delete(@NonNull Uri uri, @Nullable String selection, @Nullable String[] selectionArgs) {
        if (sUriMatcher.match(uri) != MUSIC) {
            throw new IllegalArgumentException("Deletion is not supported for " + uri);
        }
        int deleted = mDbHelper.getWritableDatabase()
                .delete(MediosEntry.TABLE_NAME, selection, selectionArgs);
        if (deleted > 0) {
            getContext().getContentResolver().notifyChange(uri, null);
        }
        return deleted;
    }

    @Override
    public int update(@NonNull Uri uri, @Nullable ContentValues contentValues, @Nullable String s, @Nullable String[] strings) {
        return 0;
    }
}
