package com.amigos.android.medios;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.content.ContextCompat;

/**
 * The runtime permission needed to read songs from shared storage. Android 13 (API 33) replaced
 * READ_EXTERNAL_STORAGE with separate permissions for each media type.
 */
final class AudioPermission {
    static final String NAME = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
            ? Manifest.permission.READ_MEDIA_AUDIO
            : Manifest.permission.READ_EXTERNAL_STORAGE;

    private AudioPermission() {}

    static boolean isGranted(Context context) {
        return ContextCompat.checkSelfPermission(context, NAME) == PackageManager.PERMISSION_GRANTED;
    }
}
