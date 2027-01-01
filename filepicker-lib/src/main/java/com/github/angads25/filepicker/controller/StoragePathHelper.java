package com.github.angads25.filepicker.controller;

import android.content.Context;
import android.os.Environment;

import java.io.File;

/**
 * Play-policy-compliant app-scoped download folder resolver (no broad storage permissions).
 */
public final class StoragePathHelper {
    private static final String DOWNLOADS_SUBDIR = "NewTubeDownloads";

    private StoragePathHelper() {}

    public static File getDownloadsDirectory(Context context) {
        if (context == null) {
            return null;
        }
        File base = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES);
        if (base == null) {
            base = context.getFilesDir();
        }
        File target = new File(base, DOWNLOADS_SUBDIR);
        if (!target.exists()) {
            //noinspection ResultOfMethodCallIgnored
            target.mkdirs();
        }
        return target;
    }

    public static String formatBytes(long bytes) {
        if (bytes < 1024L) {
            return bytes + " B";
        }
        if (bytes < 1024L * 1024L) {
            return String.format(java.util.Locale.US, "%.1f KB", bytes / 1024.0);
        }
        if (bytes < 1024L * 1024L * 1024L) {
            return String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0));
        }
        return String.format(java.util.Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0));
    }
}
