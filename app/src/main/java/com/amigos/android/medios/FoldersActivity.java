package com.amigos.android.medios;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.view.ViewCompat;
import androidx.lifecycle.ViewModelProvider;

import com.amigos.android.medios.FoldersViewModel.Folder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/** Lets people hide the songs in some folders. {@link MainActivity} then updates the song list. */
public class FoldersActivity extends AppCompatActivity {
    private final FolderAdapter adapter = new FolderAdapter();
    private List<Folder> folders = Collections.emptyList();
    /** The folders to show: those that aren't in a collapsed one. */
    private final List<Folder> visible = new ArrayList<>();
    private Set<String> expanded;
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
        list.setOnItemClickListener((parent, item, position, id) -> {
            Folder folder = visible.get(position);
            if (folder.hasFolders) {
                expandOrCollapse(folder);
            } else {
                showOrHide(folder);
            }
        });

        TextView description = findViewById(R.id.description);
        FoldersViewModel viewModel = new ViewModelProvider(this).get(FoldersViewModel.class);
        expanded = viewModel.expanded;
        viewModel.getFolders().observe(this, found -> {
            folders = found;
            description.setText(found.isEmpty() ? R.string.no_songs : R.string.folders_description);
            updateVisible();
        });
    }

    private void expandOrCollapse(Folder folder) {
        if (!expanded.remove(folder.path)) {
            expanded.add(folder.path);
        }
        updateVisible();
    }

    private void updateVisible() {
        visible.clear();
        for (Folder folder : folders) {
            // Each folder comes after the one it is in
            if (folder.parent == null
                    || expanded.contains(folder.parent.path) && visible.contains(folder.parent)) {
                visible.add(folder);
            }
        }
        adapter.notifyDataSetChanged();
    }

    private void showOrHide(Folder folder) {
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
            return visible.size();
        }

        @Override
        public Folder getItem(int position) {
            return visible.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public boolean areAllItemsEnabled() {
            return false;
        }

        @Override
        public boolean isEnabled(int position) {
            return getItem(position).hasFolders || canShow(getItem(position));
        }

        /** A folder inside a hidden one can't be switched on by itself. */
        private boolean canShow(Folder folder) {
            return !HiddenFolders.isInsideHidden(hidden, folder.path);
        }

        private boolean hasHiddenFolders(Folder folder) {
            for (Folder other : folders) {
                if (hidden.contains(other.path)
                        && HiddenFolders.isInsideHidden(Collections.singleton(folder.path), other.path)) {
                    return true;
                }
            }
            return false;
        }

        private String getDetails(Folder folder) {
            String details = getResources().getQuantityString(
                    R.plurals.song_count, folder.songCount, folder.songCount);
            if (!folder.location.equals(folder.name)) {
                details = getString(R.string.folder_details, details, folder.location);
            }
            // Can't be seen otherwise while the folder is collapsed
            if (!HiddenFolders.isHidden(hidden, folder.path) && hasHiddenFolders(folder)) {
                details = getString(R.string.folder_details, details,
                        getString(R.string.some_folders_off));
            }
            return details;
        }

        @Override
        public View getView(int position, View recycled, ViewGroup parent) {
            View view = recycled != null ? recycled : LayoutInflater.from(FoldersActivity.this)
                    .inflate(R.layout.folder_layout, parent, false);
            Folder folder = getItem(position);
            boolean enabled = canShow(folder);
            ((TextView) view.findViewById(R.id.folderName)).setText(folder.name);
            ((TextView) view.findViewById(R.id.folderDetails)).setText(getDetails(folder));

            int margin = getResources().getDimensionPixelSize(R.dimen.folder_margin);
            view.setPaddingRelative(margin * (1 + folder.depth), view.getPaddingTop(),
                    view.getPaddingEnd(), view.getPaddingBottom());
            boolean open = expanded.contains(folder.path);
            ImageView arrow = view.findViewById(R.id.folderArrow);
            arrow.setVisibility(folder.hasFolders ? View.VISIBLE : View.INVISIBLE);
            arrow.setRotation(open ? 180 : 0);
            ViewCompat.setStateDescription(view, !folder.hasFolders ? null
                    : getString(open ? R.string.folder_expanded : R.string.folder_collapsed));

            SwitchCompat shown = view.findViewById(R.id.folderSwitch);
            shown.setChecked(enabled && !hidden.contains(folder.path));
            shown.setEnabled(enabled);
            shown.setContentDescription(folder.name);
            shown.setOnClickListener(v -> showOrHide(folder));
            view.setAlpha(enabled ? 1 : 0.5f);
            return view;
        }
    }
}
