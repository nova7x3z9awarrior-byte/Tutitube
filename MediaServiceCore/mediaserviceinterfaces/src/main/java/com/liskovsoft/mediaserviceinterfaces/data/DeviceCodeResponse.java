package com.liskovsoft.mediaserviceinterfaces.data;

public final class DeviceCodeResponse {
    private final String mDeviceCode;
    private final String mUserCode;
    private final String mVerificationUrl;
    private final int mExpiresInSeconds;
    private final int mIntervalSeconds;

    public DeviceCodeResponse(
            String deviceCode,
            String userCode,
            String verificationUrl,
            int expiresInSeconds,
            int intervalSeconds
    ) {
        mDeviceCode = deviceCode != null ? deviceCode : "";
        mUserCode = userCode != null ? userCode : "";
        mVerificationUrl = verificationUrl != null ? verificationUrl : "";
        mExpiresInSeconds = Math.max(0, expiresInSeconds);
        mIntervalSeconds = Math.max(5, intervalSeconds);
    }

    public String getDeviceCode() { return mDeviceCode; }
    public String getUserCode() { return mUserCode; }
    public String getVerificationUrl() { return mVerificationUrl; }
    public int getExpiresInSeconds() { return mExpiresInSeconds; }
    public int getIntervalSeconds() { return mIntervalSeconds; }
}
