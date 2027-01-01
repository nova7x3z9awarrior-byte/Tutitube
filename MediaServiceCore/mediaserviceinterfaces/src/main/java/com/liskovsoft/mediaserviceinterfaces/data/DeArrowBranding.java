package com.liskovsoft.mediaserviceinterfaces.data;

public final class DeArrowBranding {
    private final String mVideoId;
    private final String mSuggestedTitle;
    private final String mThumbnailUrl;
    private final double mRandomTimeSeconds;
    private final boolean mLocked;

    public DeArrowBranding(
            String videoId,
            String suggestedTitle,
            String thumbnailUrl,
            double randomTimeSeconds,
            boolean locked
    ) {
        mVideoId = videoId != null ? videoId : "";
        mSuggestedTitle = suggestedTitle;
        mThumbnailUrl = thumbnailUrl;
        mRandomTimeSeconds = Math.max(0.0, randomTimeSeconds);
        mLocked = locked;
    }

    public String getVideoId() { return mVideoId; }
    public String getSuggestedTitle() { return mSuggestedTitle; }
    public String getThumbnailUrl() { return mThumbnailUrl; }
    public double getRandomTimeSeconds() { return mRandomTimeSeconds; }
    public boolean isLocked() { return mLocked; }
    public boolean hasTitleOverride() { return mSuggestedTitle != null && !mSuggestedTitle.trim().isEmpty(); }
}
