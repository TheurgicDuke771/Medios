package com.amigos.android.medios;

import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ListView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.loader.app.LoaderManager;
import androidx.loader.content.CursorLoader;
import androidx.loader.content.Loader;

import com.amigos.android.medios.data.MediosContract.MediosEntry;

/** A list of songs: all of them, or only those of one artist or album. */
public class SongListFragment extends Fragment implements LoaderManager.LoaderCallbacks<Cursor> {
    private static final String ARG_SONGS = "songs";

    private MediosCursorAdapter adapter;
    private View playButtons;

    public SongListFragment() {
        super(R.layout.fragment_song_list);
    }

    /** @param songs {@link MediosEntry#CONTENT_URI}, {@link MediosEntry#songsByArtist} or
     *              {@link MediosEntry#songsByAlbum} */
    static SongListFragment newInstance(Uri songs) {
        Bundle arguments = new Bundle();
        arguments.putString(ARG_SONGS, songs.toString());
        SongListFragment fragment = new SongListFragment();
        fragment.setArguments(arguments);
        return fragment;
    }

    private Uri getSongs() {
        return Uri.parse(requireArguments().getString(ARG_SONGS));
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        adapter = new MediosCursorAdapter(requireContext(), null);
        ListView list = view.findViewById(R.id.list);
        list.setAdapter(adapter);
        // The player gets the same songs, so that next and previous stay within this list. It gets
        // the ID of the chosen one, as the position changes if a scan adds songs.
        list.setOnItemClickListener((parent, item, position, id) -> startActivity(
                playSongs().putExtra(Player.EXTRA_SONG_ID, id)));
        playButtons = view.findViewById(R.id.playButtons);
        view.findViewById(R.id.play).setOnClickListener(button -> startActivity(playSongs()));
        view.findViewById(R.id.shuffle).setOnClickListener(button -> startActivity(
                playSongs().putExtra(Player.EXTRA_SHUFFLE, true)));
        LoaderManager.getInstance(this).initLoader(0, null, this);
    }

    private Intent playSongs() {
        return new Intent(requireContext(), Player.class).setData(getSongs());
    }

    @NonNull
    @Override
    public Loader<Cursor> onCreateLoader(int id, @Nullable Bundle args) {
        String[] projection = {
                MediosEntry._ID,
                MediosEntry.COLUMN_MUSIC_TITLE,
                MediosEntry.COLUMN_MUSIC_ARTIST
        };
        return new CursorLoader(requireContext(), getSongs(), projection, null, null, null);
    }

    @Override
    public void onLoadFinished(@NonNull Loader<Cursor> loader, Cursor songs) {
        adapter.swapCursor(songs);
        playButtons.setVisibility(adapter.isEmpty() ? View.GONE : View.VISIBLE);
    }

    @Override
    public void onLoaderReset(@NonNull Loader<Cursor> loader) {
        adapter.swapCursor(null);
    }
}
