package com.amigos.android.medios;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ListView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import androidx.lifecycle.ViewModelProvider;

import com.amigos.android.medios.FoldersViewModel.Folder;

import java.util.Collections;
import java.util.List;
import java.util.Set;

/** Lets people hide the songs in some folders. {@link MainActivity} then updates the song list. */
public class FoldersActivity extends AppCompatActivity {
    private final FolderAdapter adapter = new FolderAdapter();
    private List<Folder> folders = Collections.emptyList();
    private Set<String> hidden;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_folders);
        SystemBarInsets.applyAsPadding(findViewById(android.R.id.content));
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);

        hidden = HiddenFolders.load(this);
        ListView list = findViewById(R.id.folders);
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, item, position, id) -> toggle(folders.get(position)));

        TextView description = findViewById(R.id.description);
        new ViewModelProvider(this).get(FoldersViewModel.class).getFolders().observe(this, found -> {
            folders = found;
            description.setText(found.isEmpty() ? R.string.no_songs : R.string.folders_description);
            adapter.notifyDataSetChanged();
        });
    }

    private void toggle(Folder folder) {
        if (!hidden.remove(folder.path)) {
            hidden.add(folder.path);
        }
        HiddenFolders.save(this, hidden);
        // Folders inside this one change too
        adapter.notifyDataSetChanged();
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private class FolderAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return folders.size();
        }

        @Override
        public Folder getItem(int position) {
            return folders.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public boolean areAllItemsEnabled() {
            return false;
        }

        /** A folder inside a hidden one can't be switched on by itself. */
        @Override
        public boolean isEnabled(int position) {
            return !HiddenFolders.isInsideHidden(hidden, getItem(position).path);
        }

        @Override
        public View getView(int position, View recycled, ViewGroup parent) {
            View view = recycled != null ? recycled : LayoutInflater.from(FoldersActivity.this)
                    .inflate(R.layout.folder_layout, parent, false);
            Folder folder = getItem(position);
            boolean enabled = isEnabled(position);
            ((TextView) view.findViewById(R.id.folderName)).setText(folder.name);
            ((TextView) view.findViewById(R.id.folderDetails)).setText(getString(
                    R.string.folder_details, getResources().getQuantityString(
                            R.plurals.song_count, folder.songCount, folder.songCount),
                    folder.location));
            SwitchCompat shown = view.findViewById(R.id.folderSwitch);
            shown.setChecked(enabled && !hidden.contains(folder.path));
            shown.setEnabled(enabled);
            view.setAlpha(enabled ? 1 : 0.5f);
            return view;
        }
    }
}
