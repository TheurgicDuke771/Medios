package com.amigos.android.medios;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.viewpager2.adapter.FragmentStateAdapter;
import androidx.viewpager2.widget.ViewPager2;

import com.amigos.android.medios.data.MediosContract.MediosEntry;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.tabs.TabLayoutMediator;

/** The music library, with a tab for each way to browse it. */
public class MainActivity extends AppCompatActivity {
    private static final int[] TAB_TITLES = {
            R.string.tab_songs, R.string.tab_albums, R.string.tab_artists
    };

    private SongScanViewModel songScan;
    private ViewPager2 pager;
    private TextView messageView;

    // onResume() runs after the dialog closes and handles the result
    private final ActivityResultLauncher<String> permissionRequest = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {});

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        SystemBarInsets.applyAsPadding(findViewById(android.R.id.content));

        pager = findViewById(R.id.pager);
        pager.setAdapter(new TabAdapter(this));
        // Lists miss changes while their page is detached, and would stay empty or outdated
        pager.setOffscreenPageLimit(TAB_TITLES.length - 1);
        new TabLayoutMediator(findViewById(R.id.tabs), pager,
                (tab, position) -> tab.setText(TAB_TITLES[position])).attach();

        messageView = findViewById(R.id.message);
        messageView.setOnClickListener(v -> openAppSettings());

        songScan = new ViewModelProvider(this).get(SongScanViewModel.class);
        songScan.getSongCount().observe(this, count -> updateMessage());
        LinearProgressIndicator progress = findViewById(R.id.progress);
        songScan.isScanning().observe(this, scanning -> {
            if (scanning) {
                progress.show();
            } else {
                progress.hide();
            }
        });

        if (savedInstanceState == null && !AudioPermission.isGranted(this)) {
            permissionRequest.launch(AudioPermission.NAME);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Runs on launch, after the permission dialog, and on return from other screens
        songScan.start();
        invalidateOptionsMenu();
        updateMessage();
    }

    /** Shows a message instead of the library if there are no songs, or no access to them. */
    private void updateMessage() {
        boolean granted = AudioPermission.isGranted(this);
        Integer songCount = songScan.getSongCount().getValue();
        boolean hasSongs = songCount != null && songCount > 0;
        if (songCount == null) {
            messageView.setText(R.string.loading_songs);
        } else if (!granted) {
            messageView.setText(R.string.permission_needed);
        } else {
            messageView.setText(songScan.hasHiddenSongs()
                    ? R.string.no_songs_in_folders : R.string.no_songs);
        }
        messageView.setClickable(songCount != null && !granted);
        messageView.setVisibility(hasSongs ? View.GONE : View.VISIBLE);
        pager.setVisibility(hasSongs ? View.VISIBLE : View.GONE);
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main, menu);
        // The folders can't be found without access
        menu.findItem(R.id.chooseFolders).setVisible(AudioPermission.isGranted(this));
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == R.id.chooseFolders) {
            startActivity(new Intent(this, FoldersActivity.class));
            return true;
        } else if (item.getItemId() == R.id.embyServer) {
            startActivity(new Intent(this, ServerActivity.class));
            return true;
        } else if (item.getItemId() == R.id.about) {
            startActivity(new Intent(this, AboutActivity.class));
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void openAppSettings() {
        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", getPackageName(), null)));
    }

    private static class TabAdapter extends FragmentStateAdapter {
        TabAdapter(FragmentActivity activity) {
            super(activity);
        }

        @NonNull
        @Override
        public Fragment createFragment(int position) {
            int tab = TAB_TITLES[position];
            if (tab == R.string.tab_albums) {
                return new AlbumListFragment();
            } else if (tab == R.string.tab_artists) {
                return new ArtistListFragment();
            }
            return SongListFragment.newInstance(MediosEntry.CONTENT_URI);
        }

        @Override
        public int getItemCount() {
            return TAB_TITLES.length;
        }
    }
}
