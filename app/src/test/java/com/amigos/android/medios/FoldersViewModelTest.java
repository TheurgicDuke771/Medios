package com.amigos.android.medios;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.Set;
import java.util.TreeSet;

public class FoldersViewModelTest {
    private static final String PHONE = "/storage/emulated/0";

    private static Set<String> folders(String... names) {
        Set<String> folders = new TreeSet<>();
        for (String name : names) {
            folders.add(PHONE + name);
        }
        return folders;
    }

    @Test
    public void listsFoldersThatLeadToSeveralFolders() {
        assertEquals(folders("/Music", "/Music/A", "/Music/A/1", "/Music/A/2", "/Music/B/1"),
                FoldersViewModel.chooseListed(folders("/Music/A/1", "/Music/A/2", "/Music/B/1")));
    }

    @Test
    public void skipsFoldersThatLeadToOneFolder() {
        assertEquals(folders("/Android", "/Android/media/chat/Audio"),
                FoldersViewModel.chooseListed(folders("/Android/media/chat/Audio")));
    }

    @Test
    public void listsStorageOnlyForSongsOutsideFolders() {
        assertEquals(folders("", "/Music"),
                FoldersViewModel.chooseListed(folders("", "/Music")));
    }
}
