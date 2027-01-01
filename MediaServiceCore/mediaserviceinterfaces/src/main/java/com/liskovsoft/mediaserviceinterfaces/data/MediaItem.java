package com.liskovsoft.mediaserviceinterfaces.data;

public final class MediaItem {
    public static final int TYPE_VIDEO = 0;
    public static final int TYPE_CHANNEL = 1;
    public static final int TYPE_PLAYLIST = 2;
    public static final int TYPE_SHORT = 3;

    private final String mVideoId;
    private final String mTitle;
    private final String mAuthor;
    private final String mChannelId;
    private final String mThumbnailUrl;
    private final long mDurationMs;
    private final long mViewCount;
    private final String mPublishedText;
    private final int mType;
    private final boolean mIsLive;

    public MediaItem(
            String videoId,
            String title,
            String author,
            String channelId,
            String thumbnailUrl,
            long durationMs,
            long viewCount,
            String publishedText,
            int type,
            boolean isLive
    ) {
        mVideoId = videoId != null ? videoId : "";
        mTitle = title != null ? title : "";
        mAuthor = author != null ? author : "";
        mChannelId = channelId != null ? channelId : "";
        mThumbnailUrl = thumbnailUrl != null ? thumbnailUrl : "";
        mDurationMs = Math.max(0L, durationMs);
        mViewCount = Math.max(0L, viewCount);
        mPublishedText = publishedText != null ? publishedText : "";
        mType = type;
        mIsLive = isLive;
    }

    public String getVideoId() { return mVideoId; }
    public String getTitle() { return mTitle; }
    public String getAuthor() { return mAuthor; }
    public String getChannelId() { return mChannelId; }
    public String getThumbnailUrl() { return mThumbnailUrl; }
    public long getDurationMs() { return mDurationMs; }
    public long getViewCount() { return mViewCount; }
    public String getPublishedText() { return mPublishedText; }
    public int getType() { return mType; }
    public boolean isLive() { return mIsLive; }
    public boolean isShort() { return mType == TYPE_SHORT || (!mIsLive && mDurationMs > 0L && mDurationMs <= 60_000L && mTitle.toLowerCase(java.util.Locale.US).contains("#shorts")); }
}
