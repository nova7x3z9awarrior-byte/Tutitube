package com.liskovsoft.mediaserviceinterfaces.data;

public final class TokenResponse {
    private final String mAccessToken;
    private final String mRefreshToken;
    private final int mExpiresInSeconds;
    private final String mTokenType;
    private final String mScope;

    public TokenResponse(
            String accessToken,
            String refreshToken,
            int expiresInSeconds,
            String tokenType,
            String scope
    ) {
        mAccessToken = accessToken != null ? accessToken : "";
        mRefreshToken = refreshToken != null ? refreshToken : "";
        mExpiresInSeconds = Math.max(0, expiresInSeconds);
        mTokenType = tokenType != null ? tokenType : "Bearer";
        mScope = scope != null ? scope : "";
    }

    public String getAccessToken() { return mAccessToken; }
    public String getRefreshToken() { return mRefreshToken; }
    public int getExpiresInSeconds() { return mExpiresInSeconds; }
    public String getTokenType() { return mTokenType; }
    public String getScope() { return mScope; }
}
