package com.liskovsoft.mediaserviceinterfaces.data;

public final class AuthSession {
    public static final String SCOPE_YOUTUBE = "https://www.googleapis.com/auth/youtube";
    public static final String SCOPE_YOUTUBE_READONLY = "https://www.googleapis.com/auth/youtube.readonly";
    public static final String SCOPE_YOUTUBE_FORCE_SSL = "https://www.googleapis.com/auth/youtube.force-ssl";
    public static final String SCOPE_GDATA_LEGACY_HTTP = "http://gdata.youtube.com";
    public static final String SCOPE_GDATA_LEGACY_HTTPS = "https://gdata.youtube.com";

    private final String mAccessToken;
    private final String mRefreshToken;
    private final long mExpiresAtMs;
    private final AccountInfo mAccountInfo;
    private final String mGrantedScope;
    private final boolean mReauthRequired;

    public AuthSession(
            String accessToken,
            String refreshToken,
            long expiresAtMs,
            AccountInfo accountInfo
    ) {
        this(accessToken, refreshToken, expiresAtMs, accountInfo, "", false);
    }

    public AuthSession(
            String accessToken,
            String refreshToken,
            long expiresAtMs,
            AccountInfo accountInfo,
            String grantedScope,
            boolean reauthRequired
    ) {
        mAccessToken = accessToken != null ? accessToken : "";
        mRefreshToken = refreshToken != null ? refreshToken : "";
        mExpiresAtMs = Math.max(0L, expiresAtMs);
        mAccountInfo = accountInfo;
        mGrantedScope = grantedScope != null ? grantedScope.trim() : "";
        mReauthRequired = reauthRequired;
    }

    public String getAccessToken() { return mAccessToken; }
    public String getRefreshToken() { return mRefreshToken; }
    public long getExpiresAtMs() { return mExpiresAtMs; }
    public AccountInfo getAccountInfo() { return mAccountInfo; }
    public String getGrantedScope() { return mGrantedScope; }
    public boolean isReauthRequired() { return mReauthRequired; }

    public boolean isExpired(long nowMs, long skewMs) {
        if (mAccessToken.isEmpty()) {
            return true;
        }
        return mExpiresAtMs > 0L && nowMs + skewMs >= mExpiresAtMs;
    }

    /**
     * Returns true when the server explicitly returned a scope list and it does NOT include
     * any YouTube API scope required for browse/subscriptions/history operations.
     * Blank scope strings are treated as unverified (for legacy/proxy compatibility) so the
     * first API call validates them safely.
     */
    public boolean isScopeExplicitlyInsufficient() {
        return isScopeExplicitlyInsufficient(mGrantedScope);
    }

    public static boolean hasYouTubeScope(String scopeString) {
        if (scopeString == null) {
            return false;
        }
        String trimmed = scopeString.trim();
        if (trimmed.isEmpty()) {
            return false;
        }
        String[] parts = trimmed.split("\\s+");
        for (String part : parts) {
            if (SCOPE_YOUTUBE.equals(part)
                    || SCOPE_YOUTUBE_READONLY.equals(part)
                    || SCOPE_YOUTUBE_FORCE_SSL.equals(part)
                    || SCOPE_GDATA_LEGACY_HTTP.equals(part)
                    || SCOPE_GDATA_LEGACY_HTTPS.equals(part)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isScopeExplicitlyInsufficient(String scopeString) {
        if (scopeString == null || scopeString.trim().isEmpty()) {
            return false;
        }
        return !hasYouTubeScope(scopeString);
    }

    public AuthSession asReauthRequired(String rejectedScope) {
        String effectiveScope = (rejectedScope != null && !rejectedScope.trim().isEmpty())
                ? rejectedScope.trim()
                : mGrantedScope;
        return new AuthSession("", "", 0L, mAccountInfo, effectiveScope, true);
    }

    public AuthSession withRefreshedToken(
            String newAccessToken,
            String newRefreshToken,
            long newExpiresAtMs,
            String returnedScope
    ) {
        String effectiveRefresh = (newRefreshToken != null && !newRefreshToken.isEmpty())
                ? newRefreshToken
                : mRefreshToken;
        // Per RFC 6749 §5.1, omitted scope on refresh retains the previously granted scope;
        // a present scope supersedes it so downgrades are detected immediately.
        String effectiveScope = (returnedScope != null && !returnedScope.trim().isEmpty())
                ? returnedScope.trim()
                : mGrantedScope;
        boolean insufficient = isScopeExplicitlyInsufficient(effectiveScope);
        return new AuthSession(
                insufficient ? "" : newAccessToken,
                insufficient ? "" : effectiveRefresh,
                insufficient ? 0L : newExpiresAtMs,
                mAccountInfo,
                effectiveScope,
                insufficient
        );
    }
}
