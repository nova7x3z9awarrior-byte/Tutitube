package com.liskovsoft.appupdatechecker2;

import com.liskovsoft.appupdatechecker2.core.VersionInfo;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.sharedutils.mylogger.Log;

/**
 * Semantic version comparator and release metadata checker without dynamic code loading.
 */
public final class AppUpdateChecker {
    private static final String TAG = "AppUpdateChecker";
    private final int mCurrentVersionCode;
    private final String mCurrentVersionName;

    public AppUpdateChecker(int currentVersionCode, String currentVersionName) {
        mCurrentVersionCode = currentVersionCode;
        mCurrentVersionName = currentVersionName != null ? currentVersionName : "1.0";
    }

    public VersionInfo evaluateRelease(int remoteCode, String remoteName, String changelog, String url) {
        boolean newer = remoteCode > mCurrentVersionCode || compareSemVer(remoteName, mCurrentVersionName) > 0;
        Log.d(TAG, "Evaluated release " + remoteName + " (" + remoteCode + ") -> newer=" + newer);
        return new VersionInfo(remoteName, remoteCode, changelog, url, newer);
    }

    public static int compareSemVer(String a, String b) {
        if (Helpers.isNullOrBlank(a) && Helpers.isNullOrBlank(b)) {
            return 0;
        }
        String[] partsA = sanitizeSemVer(a).split("\\.");
        String[] partsB = sanitizeSemVer(b).split("\\.");
        int max = Math.max(partsA.length, partsB.length);
        for (int i = 0; i < max; i++) {
            int valA = i < partsA.length ? parsePart(partsA[i]) : 0;
            int valB = i < partsB.length ? parsePart(partsB[i]) : 0;
            if (valA != valB) {
                return Integer.compare(valA, valB);
            }
        }
        return 0;
    }

    private static String sanitizeSemVer(String value) {
        if (Helpers.isNullOrBlank(value)) {
            return "0";
        }
        String trimmed = value.trim();
        return trimmed.startsWith("v") || trimmed.startsWith("V") ? trimmed.substring(1) : trimmed;
    }

    private static int parsePart(String part) {
        int end = 0;
        while (end < part.length() && Character.isDigit(part.charAt(end))) {
            end++;
        }
        if (end == 0) {
            return 0;
        }
        try {
            return Integer.parseInt(part.substring(0, end));
        } catch (NumberFormatException ex) {
            return 0;
        }
    }
}
