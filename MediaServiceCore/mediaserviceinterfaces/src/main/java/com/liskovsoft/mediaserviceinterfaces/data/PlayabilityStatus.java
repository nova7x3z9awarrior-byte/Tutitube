package com.liskovsoft.mediaserviceinterfaces.data;

/**
 * Classified YouTube /player playabilityStatus so UI and fallback logic can distinguish
 * unavailable, age-restricted, region-restricted, login-required, and blocked videos.
 */
public final class PlayabilityStatus {
    public enum Kind {
        OK,
        UNAVAILABLE,
        AGE_RESTRICTED,
        REGION_RESTRICTED,
        LOGIN_REQUIRED,
        TEMPORARILY_BLOCKED,
        LIVE_STREAM_OFFLINE,
        ERROR
    }

    private final Kind mKind;
    private final String mRawStatus;
    private final String mReason;

    public PlayabilityStatus(Kind kind, String rawStatus, String reason) {
        mKind = kind != null ? kind : Kind.ERROR;
        mRawStatus = rawStatus != null ? rawStatus : "";
        mReason = reason != null ? reason : "";
    }

    public static PlayabilityStatus ok() {
        return new PlayabilityStatus(Kind.OK, "OK", "");
    }

    public Kind getKind() { return mKind; }
    public String getRawStatus() { return mRawStatus; }
    public String getReason() { return mReason; }
    public boolean isPlayable() { return mKind == Kind.OK; }
}
