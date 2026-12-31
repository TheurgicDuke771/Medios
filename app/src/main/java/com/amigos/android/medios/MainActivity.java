package com.amigos.android.medios;

import android.app.LoaderManager;
import android.content.CursorLoader;
import android.content.Intent;
import android.content.Loader;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ListView;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.amigos.android.medios.data.MediosContract.MediosEntry;

public class MainActivity extends AppCompatActivity implements LoaderManager.LoaderCallbacks<Cursor>{
    private static final int MEDIOS_LOADER =0;
    MediosCursorAdapter mediosCursorAdapter;
    private SongScanViewModel songScan;
    private TextView emptyView;

    // onResume() runs after the dialog closes and handles the result
    private final ActivityResultLauncher<String> permissionRequest = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {});

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        SystemBarInsets.applyAsPadding(findViewById(android.R.id.content));

        ListView mediosListView = (ListView) findViewById(R.id.lvPlaylist);

        mediosCursorAdapter = new MediosCursorAdapter(this, null);
        mediosListView.setAdapter(mediosCursorAdapter);

        emptyView = findViewById(R.id.emptyView);
        emptyView.setOnClickListener(v -> openAppSettings());
        mediosListView.setEmptyView(emptyView);

        mediosListView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> adapterView, View view, int position, long id) {
                Intent intent = new Intent(MainActivity.this, Player.class);

                // Send the ID, as the position changes if a scan adds songs
                intent.putExtra(Player.EXTRA_SONG_ID, id);

                //Launch the Player activity
                startActivity(intent);
            }
        });

        songScan = new ViewModelProvider(this).get(SongScanViewModel.class);
        songScan.getSongCount().observe(this,
                count -> emptyView.setText(count == 0 ? getString(R.string.no_songs) : null));

        //kickoff the loader
        getLoaderManager().initLoader(MEDIOS_LOADER, null, this);

        if (savedInstanceState == null && !AudioPermission.isGranted(this)) {
            permissionRequest.launch(AudioPermission.NAME);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Runs on launch, after the permission dialog, and on return from the settings screen
        boolean granted = AudioPermission.isGranted(this);
        emptyView.setClickable(!granted);
        if (granted) {
            songScan.start();
        } else {
            emptyView.setText(R.string.permission_needed);
        }
    }

    private void openAppSettings() {
        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", getPackageName(), null)));
    }

    @Override
    public Loader<Cursor> onCreateLoader(int i, Bundle bundle) {
        // Define a projection that specifies the columns from the table we care about.
        String[] projection = {
                MediosEntry._ID,
                MediosEntry.COLUMN_MUSIC_TITLE,
                MediosEntry.COLUMN_MUSIC_ARTIST
        };

        return new CursorLoader(this,
                MediosEntry.CONTENT_URI,
                projection,
                null,
                null,
                MediosEntry.SORT_ORDER);
    }

    @Override
    public void onLoadFinished(Loader<Cursor> loader, Cursor data) {
        mediosCursorAdapter.swapCursor(data);
    }

    @Override
    public void onLoaderReset(Loader<Cursor> loader) {
        mediosCursorAdapter.swapCursor(null);
    }
}
