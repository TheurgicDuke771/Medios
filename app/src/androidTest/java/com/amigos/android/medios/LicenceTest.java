package com.amigos.android.medios;

import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.IOException;

@RunWith(AndroidJUnit4.class)
public class LicenceTest {
    private final Context context =
            InstrumentationRegistry.getInstrumentation().getTargetContext();

    @Test
    public void appContainsLicences() throws IOException {
        assertTrue(LicenceActivity.read(context, LicenceActivity.MEDIOS)
                .contains("GNU GENERAL PUBLIC LICENSE"));
        String libraries = LicenceActivity.read(context, LicenceActivity.LIBRARIES);
        assertTrue(libraries.contains("Apache License"));
        assertTrue(libraries.contains("Xcellent Creations"));
    }
}
