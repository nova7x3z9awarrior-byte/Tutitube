package com.liskovsoft.sharedutils.mylogger;

/**
 * Lightweight, allocation-conscious logger mirroring SmartTube's SharedUtils logger API.
 */
public final class Log {
    private static final String PREFIX = "NewTube/";
    private static volatile boolean sDebugEnabled = true;

    private Log() {}

    public static void setDebugEnabled(boolean enabled) {
        sDebugEnabled = enabled;
    }

    public static boolean isDebugEnabled() {
        return sDebugEnabled;
    }

    public static void d(String tag, String msg) {
        if (sDebugEnabled && msg != null) {
            android.util.Log.d(formatTag(tag), msg);
        }
    }

    public static void i(String tag, String msg) {
        if (msg != null) {
            android.util.Log.i(formatTag(tag), msg);
        }
    }

    public static void w(String tag, String msg) {
        if (msg != null) {
            android.util.Log.w(formatTag(tag), msg);
        }
    }

    public static void e(String tag, String msg) {
        if (msg != null) {
            android.util.Log.e(formatTag(tag), msg);
        }
    }

    public static void e(String tag, String msg, Throwable error) {
        android.util.Log.e(formatTag(tag), msg != null ? msg : "", error);
    }

    private static String formatTag(String tag) {
        return tag == null || tag.isEmpty() ? "NewTube" : PREFIX + tag;
    }
}
