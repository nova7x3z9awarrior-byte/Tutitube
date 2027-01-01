package com.liskovsoft.sharedutils.helpers;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

/**
 * Main-thread-safe toast helper using application context to prevent Activity leaks.
 */
public final class MessageHelpers {
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    private MessageHelpers() {}

    public static void showMessage(Context context, String message) {
        show(context, message, Toast.LENGTH_SHORT);
    }

    public static void showLongMessage(Context context, String message) {
        show(context, message, Toast.LENGTH_LONG);
    }

    private static void show(Context context, String message, int duration) {
        if (context == null || Helpers.isNullOrBlank(message)) {
            return;
        }
        final Context appContext = context.getApplicationContext();
        if (Looper.myLooper() == Looper.getMainLooper()) {
            Toast.makeText(appContext, message, duration).show();
        } else {
            MAIN_HANDLER.post(() -> Toast.makeText(appContext, message, duration).show());
        }
    }
}
