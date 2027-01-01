package com.liskovsoft.sharedutils.prefs;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Thread-safe, application-context-backed preferences holder.
 */
public final class GlobalPreferences {
    private static final String PREFS_NAME = "newtube_global_prefs";
    private static volatile GlobalPreferences sInstance;
    private final SharedPreferences mPrefs;

    private GlobalPreferences(Context context) {
        mPrefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static GlobalPreferences instance(Context context) {
        if (sInstance == null) {
            synchronized (GlobalPreferences.class) {
                if (sInstance == null) {
                    sInstance = new GlobalPreferences(context);
                }
            }
        }
        return sInstance;
    }

    public boolean getBoolean(String key, boolean defaultValue) {
        return mPrefs.getBoolean(key, defaultValue);
    }

    public void putBoolean(String key, boolean value) {
        mPrefs.edit().putBoolean(key, value).apply();
    }

    public String getString(String key, String defaultValue) {
        return mPrefs.getString(key, defaultValue);
    }

    public void putString(String key, String value) {
        mPrefs.edit().putString(key, value).apply();
    }

    public int getInt(String key, int defaultValue) {
        return mPrefs.getInt(key, defaultValue);
    }

    public void putInt(String key, int value) {
        mPrefs.edit().putInt(key, value).apply();
    }
}
