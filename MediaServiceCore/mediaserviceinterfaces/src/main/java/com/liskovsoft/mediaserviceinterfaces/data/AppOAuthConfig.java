package com.liskovsoft.mediaserviceinterfaces.data;

/**
 * Runtime OAuth client configuration retrieved from the upstream configuration endpoint
 * or supplied at build time via BuildConfig. Never log field values.
 */
public final class AppOAuthConfig {
    private final String mClientId;
    private final String mClientSecret;
    private final String mSource;

    public AppOAuthConfig(String clientId, String clientSecret, String source) {
        mClientId = clientId != null ? clientId.trim() : "";
        mClientSecret = clientSecret != null ? clientSecret.trim() : "";
        mSource = source != null ? source : "";
    }

    public String getClientId() { return mClientId; }
    public String getClientSecret() { return mClientSecret; }
    public String getSource() { return mSource; }
    public boolean isUsable() { return !mClientId.isEmpty(); }
}
