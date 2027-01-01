package com.amigos.android.medios.data;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import com.amigos.android.medios.data.MediosContract.*;

/**
 * Created by Arijit on 15-07-2017.
 */

public class MediosDbHelper extends SQLiteOpenHelper {

    public static final String DATABASE_NAME = "music.db";
    private static final int DATABASE_VERSION = 5;

    public MediosDbHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }
    @Override
    public void onCreate(SQLiteDatabase db) {
        // Create a String that contains the SQL statement to create the music table
        String SQL_CREATE_MUSIC_TABLE =  "CREATE TABLE " + MediosEntry.TABLE_NAME + " ("
                + MediosEntry._ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + MediosEntry.COLUMN_MUSIC_TITLE + " TEXT NOT NULL, "
                + MediosEntry.COLUMN_MUSIC_URI + " TEXT NOT NULL UNIQUE ON CONFLICT IGNORE, "
                + MediosEntry.COLUMN_MUSIC_SOURCE + " TEXT NOT NULL, "
                + MediosEntry.COLUMN_MUSIC_COVER + " TEXT, "
                + MediosEntry.COLUMN_MUSIC_ALBUM + " TEXT, "
                + MediosEntry.COLUMN_MUSIC_ALBUM_ID + " TEXT, "
                + MediosEntry.COLUMN_MUSIC_ALBUM_ARTIST + " TEXT, "
                + MediosEntry.COLUMN_MUSIC_TRACK + " INTEGER, "
                + MediosEntry.COLUMN_MUSIC_ARTIST + " TEXT, "
                + MediosEntry.COLUMN_MUSIC_GENRE + " TEXT, "
                + MediosEntry.COLUMN_MUSIC_YEAR + " INTEGER, "
                + MediosEntry.COLUMN_MUSIC_DURATION + " INTEGER, "
                + MediosEntry.COLUMN_MUSIC_MATCH_KEY + " TEXT, "
                + MediosEntry.COLUMN_MUSIC_COPY_OF + " INTEGER);";

        // Execute the SQL statement
        db.execSQL(SQL_CREATE_MUSIC_TABLE);
        db.execSQL("CREATE INDEX music_album ON " + MediosEntry.TABLE_NAME
                + " (" + MediosEntry.COLUMN_MUSIC_ALBUM_ID + ")");
        createMatchIndex(db);
    }

    /** Makes it fast to find copies of a song. */
    private static void createMatchIndex(SQLiteDatabase db) {
        db.execSQL("CREATE INDEX music_match ON " + MediosEntry.TABLE_NAME
                + " (" + MediosEntry.COLUMN_MUSIC_MATCH_KEY + ")");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion == 4) {
            // Keep the songs, as the server may be out of reach now
            db.execSQL("ALTER TABLE " + MediosEntry.TABLE_NAME
                    + " ADD COLUMN " + MediosEntry.COLUMN_MUSIC_MATCH_KEY + " TEXT");
            db.execSQL("ALTER TABLE " + MediosEntry.TABLE_NAME
                    + " ADD COLUMN " + MediosEntry.COLUMN_MUSIC_COPY_OF + " INTEGER");
            createMatchIndex(db);
            return;
        }
        // Everything in the table comes from the music sources, so the next scan adds it all again
        db.execSQL("DROP TABLE " + MediosEntry.TABLE_NAME);
        onCreate(db);
    }
}
