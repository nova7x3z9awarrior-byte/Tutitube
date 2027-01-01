package com.liskovsoft.appupdatechecker2.core;

/**
 * Immutable release metadata model for update availability checks.
 */
public final class VersionInfo {
    private final String mVersionName;
    private final int mVersionCode;
    private final String mChangelog;
    private final String mReleaseUrl;
    private final boolean mUpdateAvailable;

    public VersionInfo(
            String versionName,
            int versionCode,
            String changelog,
            String releaseUrl,
            boolean updateAvailable
    ) {
        mVersionName = versionName != null ? versionName : "";
        mVersionCode = versionCode;
        mChangelog = changelog != null ? changelog : "";
        mReleaseUrl = releaseUrl != null ? releaseUrl : "";
        mUpdateAvailable = updateAvailable;
    }

    public String getVersionName() {
        return mVersionName;
    }

    public int getVersionCode() {
        return mVersionCode;
    }

    public String getChangelog() {
        return mChangelog;
    }

    public String getReleaseUrl() {
        return mReleaseUrl;
    }

    public boolean isUpdateAvailable() {
        return mUpdateAvailable;
    }
}
