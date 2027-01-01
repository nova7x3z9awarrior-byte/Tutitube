package com.liskovsoft.mediaserviceinterfaces.data;

public final class AccountInfo {
    private final String mAccountId;
    private final String mDisplayName;
    private final String mEmail;
    private final String mAvatarUrl;

    public AccountInfo(String accountId, String displayName, String email, String avatarUrl) {
        mAccountId = accountId != null ? accountId : "";
        mDisplayName = displayName != null ? displayName : "";
        mEmail = email != null ? email : "";
        mAvatarUrl = avatarUrl != null ? avatarUrl : "";
    }

    public String getAccountId() { return mAccountId; }
    public String getDisplayName() { return mDisplayName; }
    public String getEmail() { return mEmail; }
    public String getAvatarUrl() { return mAvatarUrl; }
}
