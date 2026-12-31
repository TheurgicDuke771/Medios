package com.amigos.android.medios;

import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CursorAdapter;
import android.widget.ListView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.loader.app.LoaderManager;
import androidx.loader.content.CursorLoader;
import androidx.loader.content.Loader;

import com.amigos.android.medios.data.MediosContract.ArtistEntry;
import com.amigos.android.medios.data.MediosContract.MediosEntry;

/** All artists, with their number of songs. */
public class ArtistListFragment extends Fragment implements LoaderManager.LoaderCallbacks<Cursor> {
    private ArtistAdapter adapter;

    public ArtistListFragment() {
        super(R.layout.fragment_list);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        adapter = new ArtistAdapter(requireContext());
        ListView list = view.findViewById(R.id.list);
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, item, position, id) -> {
            String artist = getArtist((Cursor) adapter.getItem(position));
            startActivity(new Intent(requireContext(), SongListActivity.class)
                    .setData(MediosEntry.songsByArtist(artist))
                    .putExtra(SongListActivity.EXTRA_TITLE, getDisplayName(requireContext(), artist)));
        });
        LoaderManager.getInstance(this).initLoader(0, null, this);
    }

    @NonNull
    @Override
    public Loader<Cursor> onCreateLoader(int id, @Nullable Bundle args) {
        return new CursorLoader(requireContext(), ArtistEntry.CONTENT_URI, null, null, null, null);
    }

    @Override
    public void onLoadFinished(@NonNull Loader<Cursor> loader, Cursor artists) {
        adapter.swapCursor(artists);
    }

    @Override
    public void onLoaderReset(@NonNull Loader<Cursor> loader) {
        adapter.swapCursor(null);
    }

    /** Returns null for songs without an artist. */
    @Nullable
    private static String getArtist(Cursor cursor) {
        return cursor.getString(cursor.getColumnIndexOrThrow(MediosEntry.COLUMN_MUSIC_ARTIST));
    }

    private static String getDisplayName(Context context, @Nullable String artist) {
        return artist == null ? context.getString(R.string.unknown_artist) : artist;
    }

    private static class ArtistAdapter extends CursorAdapter {
        ArtistAdapter(Context context) {
            super(context, null, 0);
        }

        @Override
        public View newView(Context context, Cursor cursor, ViewGroup parent) {
            return LayoutInflater.from(context).inflate(R.layout.songs_layout, parent, false);
        }

        @Override
        public void bindView(View view, Context context, Cursor cursor) {
            int songs = cursor.getInt(cursor.getColumnIndexOrThrow(ArtistEntry.COLUMN_SONG_COUNT));
            ((TextView) view.findViewById(R.id.songName))
                    .setText(getDisplayName(context, getArtist(cursor)));
            ((TextView) view.findViewById(R.id.artistName)).setText(
                    context.getResources().getQuantityString(R.plurals.song_count, songs, songs));
        }
    }
}
