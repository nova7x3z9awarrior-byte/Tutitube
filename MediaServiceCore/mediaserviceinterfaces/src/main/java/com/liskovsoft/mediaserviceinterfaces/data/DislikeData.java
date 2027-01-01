package com.liskovsoft.mediaserviceinterfaces.data;

public final class DislikeData {
    private final String mVideoId;
    private final long mLikes;
    private final long mDislikes;
    private final double mRating;
    private final long mViewCount;
    private final boolean mDeleted;

    public DislikeData(
            String videoId,
            long likes,
            long dislikes,
            double rating,
            long viewCount,
            boolean deleted
    ) {
        mVideoId = videoId != null ? videoId : "";
        mLikes = Math.max(0L, likes);
        mDislikes = Math.max(0L, dislikes);
        mRating = rating;
        mViewCount = Math.max(0L, viewCount);
        mDeleted = deleted;
    }

    public String getVideoId() { return mVideoId; }
    public long getLikes() { return mLikes; }
    public long getDislikes() { return mDislikes; }
    public double getRating() { return mRating; }
    public long getViewCount() { return mViewCount; }
    public boolean isDeleted() { return mDeleted; }
}
