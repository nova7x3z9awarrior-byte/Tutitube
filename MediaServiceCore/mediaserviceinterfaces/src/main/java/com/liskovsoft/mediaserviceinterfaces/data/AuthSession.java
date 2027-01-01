package com.liskovsoft.mediaserviceinterfaces.data;

public final class AuthSession {
    private final String mAccessToken;
    private final String mRefreshToken;
    private final long mExpiresAtMs;
    private final AccountInfo mAccountInfo;

    public AuthSession(
            String accessToken,
            String refreshToken,
            long expiresAtMs,
            AccountInfo accountInfo
    ) {
        mAccessToken = accessToken != null ? accessToken : "";
        mRefreshToken = refreshToken != null ? refreshToken : "";
        mExpiresAtMs = Math.max(0L, expiresAtMs);
        mAccountInfo = accountInfo;
    }

    public String getAccessToken() { return mAccessToken; }
    public String getRefreshToken() { return mRefreshToken; }
    public long getExpiresAtMs() { return mExpiresAtMs; }
    public AccountInfo getAccountInfo() { return mAccountInfo; }

    public boolean isExpired(long nowMs, long skewMs) {
        if (mAccessToken.isEmpty()) {
            return true;
        }
        return mExpiresAtMs > 0L && nowMs + skewMs >= mExpiresAtMs;
    }
}
