package com.amigos.android.medios;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Collections;
import java.util.Set;

public class HiddenFoldersTest {
    private static final String PHONE = "/storage/emulated/0";
    private static final Set<String> CALLS = Collections.singleton(PHONE + "/Calls");

    @Test
    public void hidesFolderAndFoldersInside() {
        assertTrue(HiddenFolders.isHidden(CALLS, PHONE + "/Calls"));
        assertTrue(HiddenFolders.isHidden(CALLS, PHONE + "/Calls/2027/01"));
        assertFalse(HiddenFolders.isInsideHidden(CALLS, PHONE + "/Calls"));
        assertTrue(HiddenFolders.isInsideHidden(CALLS, PHONE + "/Calls/2027/01"));
    }

    @Test
    public void showsOtherFolders() {
        assertFalse(HiddenFolders.isHidden(CALLS, PHONE));
        assertFalse(HiddenFolders.isHidden(CALLS, PHONE + "/Calls 2"));
        assertFalse(HiddenFolders.isHidden(CALLS, "/storage/1234-ABCD/Calls"));
    }

    @Test
    public void hidingStorageOnlyHidesSongsOutsideFolders() {
        for (String storage : new String[] {PHONE, "/storage/1234-ABCD"}) {
            Set<String> hidden = Collections.singleton(storage);
            assertTrue(HiddenFolders.isHidden(hidden, storage));
            assertFalse(HiddenFolders.isHidden(hidden, storage + "/Music"));
            assertFalse(HiddenFolders.isHidden(hidden, storage + "/Music/Rock"));
        }
    }
}
