package com.amigos.android.medios;

import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CursorAdapter;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.loader.app.LoaderManager;
import androidx.loader.content.CursorLoader;
import androidx.loader.content.Loader;

import com.amigos.android.medios.data.MediosContract.AlbumEntry;
import com.amigos.android.medios.data.MediosContract.MediosEntry;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;

/** A grid of all albums, with their covers. */
public class AlbumListFragment extends Fragment implements LoaderManager.LoaderCallbacks<Cursor> {
    private AlbumAdapter adapter;

    public AlbumListFragment() {
        super(R.layout.fragment_album_list);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        adapter = new AlbumAdapter();
        GridView grid = view.findViewById(R.id.grid);
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((parent, item, position, id) -> {
            Cursor album = (Cursor) adapter.getItem(position);
            startActivity(new Intent(requireContext(), SongListActivity.class)
                    .setData(MediosEntry.songsByAlbum(getAlbumId(album)))
                    .putExtra(SongListActivity.EXTRA_TITLE, getName(album)));
        });
        LoaderManager.getInstance(this).initLoader(0, null, this);
    }

    @NonNull
    @Override
    public Loader<Cursor> onCreateLoader(int id, @Nullable Bundle args) {
        return new CursorLoader(requireContext(), AlbumEntry.CONTENT_URI, null, null, null, null);
    }

    @Override
    public void onLoadFinished(@NonNull Loader<Cursor> loader, Cursor albums) {
        adapter.swapCursor(albums);
    }

    @Override
    public void onLoaderReset(@NonNull Loader<Cursor> loader) {
        adapter.swapCursor(null);
    }

    private static String getAlbumId(Cursor album) {
        return album.getString(album.getColumnIndexOrThrow(MediosEntry.COLUMN_MUSIC_ALBUM_ID));
    }

    private String getName(Cursor album) {
        String name = album.getString(album.getColumnIndexOrThrow(MediosEntry.COLUMN_MUSIC_ALBUM));
        return name == null ? getString(R.string.unknown_album) : name;
    }

    private String getArtist(Cursor album) {
        String artist = album.getString(album.getColumnIndexOrThrow(AlbumEntry.COLUMN_ARTIST));
        if (artist != null) {
            return artist;
        }
        int artists = album.getInt(album.getColumnIndexOrThrow(AlbumEntry.COLUMN_ARTIST_COUNT));
        return getString(artists == 0 ? R.string.unknown_artist : R.string.various_artists);
    }

    private class AlbumAdapter extends CursorAdapter {
        AlbumAdapter() {
            super(requireContext(), null, 0);
        }

        @Override
        public View newView(Context context, Cursor cursor, ViewGroup parent) {
            return LayoutInflater.from(context).inflate(R.layout.album_layout, parent, false);
        }

        @Override
        public void bindView(View view, Context context, Cursor album) {
            ((TextView) view.findViewById(R.id.albumName)).setText(getName(album));
            ((TextView) view.findViewById(R.id.albumArtist)).setText(getArtist(album));
            String cover = album.getString(
                    album.getColumnIndexOrThrow(MediosEntry.COLUMN_MUSIC_COVER));
            // Android stores the covers of files already, and they may change. Those from servers
            // have to be downloaded, and get a new address if they change.
            boolean isOnPhone = cover != null && cover.startsWith("content:");
            Glide.with(AlbumListFragment.this)
                    .load(cover)
                    .diskCacheStrategy(
                            isOnPhone ? DiskCacheStrategy.NONE : DiskCacheStrategy.AUTOMATIC)
                    .placeholder(R.drawable.album_no_cover)
                    .error(R.drawable.album_no_cover)
                    .into((ImageView) view.findViewById(R.id.albumCover));
        }
    }
}
