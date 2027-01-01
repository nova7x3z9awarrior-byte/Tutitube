package com.liskovsoft.mediaserviceinterfaces.data;

import java.util.Collections;
import java.util.List;

public final class MediaItemFormatInfo {
    private final String mVideoId;
    private final String mTitle;
    private final String mAuthor;
    private final String mDescription;
    private final String mHlsManifestUrl;
    private final String mDashManifestUrl;
    private final long mDurationMs;
    private final boolean mIsLive;
    private final List<String> mAdaptiveUrls;

    public MediaItemFormatInfo(
            String videoId,
            String title,
            String author,
            String description,
            String hlsManifestUrl,
            String dashManifestUrl,
            long durationMs,
            boolean isLive,
            List<String> adaptiveUrls
    ) {
        mVideoId = videoId != null ? videoId : "";
        mTitle = title != null ? title : "";
        mAuthor = author != null ? author : "";
        mDescription = description != null ? description : "";
        mHlsManifestUrl = hlsManifestUrl;
        mDashManifestUrl = dashManifestUrl;
        mDurationMs = Math.max(0L, durationMs);
        mIsLive = isLive;
        mAdaptiveUrls = adaptiveUrls != null ? Collections.unmodifiableList(adaptiveUrls) : Collections.emptyList();
    }

    public String getVideoId() { return mVideoId; }
    public String getTitle() { return mTitle; }
    public String getAuthor() { return mAuthor; }
    public String getDescription() { return mDescription; }
    public String getHlsManifestUrl() { return mHlsManifestUrl; }
    public String getDashManifestUrl() { return mDashManifestUrl; }
    public long getDurationMs() { return mDurationMs; }
    public boolean isLive() { return mIsLive; }
    public List<String> getAdaptiveUrls() { return mAdaptiveUrls; }
}
