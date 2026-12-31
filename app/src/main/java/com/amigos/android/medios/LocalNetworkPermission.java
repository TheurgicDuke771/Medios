package com.amigos.android.medios;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.content.ContextCompat;

/** The permission needed to reach a server on the home network, since Android 17 (API 37). */
@SuppressLint("InlinedApi")
final class LocalNetworkPermission {
    static final String NAME = Manifest.permission.ACCESS_LOCAL_NETWORK;

    private LocalNetworkPermission() {}

    static boolean isGranted(Context context) {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.CINNAMON_BUN
                || ContextCompat.checkSelfPermission(context, NAME)
                == PackageManager.PERMISSION_GRANTED;
    }
}
