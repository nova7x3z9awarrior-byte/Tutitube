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
    private final List<MediaFormatStream> mFormats;
    private final PlayabilityStatus mPlayabilityStatus;
    private final String mClientUsed;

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
        this(
                videoId,
                title,
                author,
                description,
                hlsManifestUrl,
                dashManifestUrl,
                durationMs,
                isLive,
                adaptiveUrls,
                Collections.emptyList(),
                PlayabilityStatus.ok(),
                ""
        );
    }

    public MediaItemFormatInfo(
            String videoId,
            String title,
            String author,
            String description,
            String hlsManifestUrl,
            String dashManifestUrl,
            long durationMs,
            boolean isLive,
            List<String> adaptiveUrls,
            List<MediaFormatStream> formats,
            PlayabilityStatus playabilityStatus,
            String clientUsed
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
        mFormats = formats != null ? Collections.unmodifiableList(formats) : Collections.emptyList();
        mPlayabilityStatus = playabilityStatus != null ? playabilityStatus : PlayabilityStatus.ok();
        mClientUsed = clientUsed != null ? clientUsed : "";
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
    public List<MediaFormatStream> getFormats() { return mFormats; }
    public PlayabilityStatus getPlayabilityStatus() { return mPlayabilityStatus; }
    public String getClientUsed() { return mClientUsed; }

    public boolean hasPlayableDirectStream() {
        return selectPlayableStreamUrl(1080, false) != null;
    }

    public boolean hasPlayableAudioStream() {
        return selectPlayableStreamUrl(1080, true) != null;
    }

    public int getCipheredFormatCount() {
        int count = 0;
        for (MediaFormatStream fmt : mFormats) {
            if (fmt != null && fmt.isCiphered()) {
                count++;
            }
        }
        return count;
    }

    public boolean hasNParamInFormats() {
        for (MediaFormatStream fmt : mFormats) {
            if (fmt != null && fmt.hasNParam()) {
                return true;
            }
        }
        return false;
    }

    public boolean hasCipheredOnlyFormats() {
        return !hasPlayableDirectStream() && getCipheredFormatCount() > 0;
    }

    /**
     * Selects a validated, non-ciphered HTTPS stream URL matching user preferences.
     * Prefers HLS/DASH manifests or muxed MP4 streams for video playback so audio is never missing.
     * Never returns an unresolved signatureCipher / cipher URL.
     */
    public String selectPlayableStreamUrl(int maxQualityHeight, boolean audioOnly) {
        if (audioOnly) {
            MediaFormatStream bestAudio = null;
            for (MediaFormatStream fmt : mFormats) {
                if (fmt == null || !fmt.isPlayableDirect() || !fmt.isAudioOnly()) continue;
                if (bestAudio == null || fmt.getBitrate() > bestAudio.getBitrate()) {
                    bestAudio = fmt;
                }
            }
            if (bestAudio != null) return bestAudio.getDirectUrl();
            if (isValidHttps(mHlsManifestUrl)) return mHlsManifestUrl;
            if (isValidHttps(mDashManifestUrl)) return mDashManifestUrl;
            MediaFormatStream fallbackMuxed = pickLowestMuxed();
            return fallbackMuxed != null ? fallbackMuxed.getDirectUrl() : null;
        }

        if (mIsLive && isValidHttps(mHlsManifestUrl)) {
            return mHlsManifestUrl;
        }

        // Prefer muxed progressive stream when user explicitly caps quality (e.g. 360p/720p) and a matching muxed stream exists.
        MediaFormatStream bestMuxed = pickBestMuxed(maxQualityHeight);
        if (bestMuxed != null && maxQualityHeight <= 720 && bestMuxed.getHeight() > 0 && bestMuxed.getHeight() <= maxQualityHeight) {
            return bestMuxed.getDirectUrl();
        }
        if (isValidHttps(mHlsManifestUrl)) {
            return mHlsManifestUrl;
        }
        if (isValidHttps(mDashManifestUrl)) {
            return mDashManifestUrl;
        }
        if (bestMuxed != null) {
            return bestMuxed.getDirectUrl();
        }
        // Fallback only for direct audio-only streams if nothing else is available (never pass video-only without audio).
        return null;
    }

    private MediaFormatStream pickBestMuxed(int maxQualityHeight) {
        MediaFormatStream bestUnderCap = null;
        MediaFormatStream lowestOverall = null;
        for (MediaFormatStream fmt : mFormats) {
            if (fmt == null || !fmt.isPlayableDirect() || !fmt.isMuxed()) continue;
            if (lowestOverall == null || fmt.getHeight() < lowestOverall.getHeight()) {
                lowestOverall = fmt;
            }
            if (fmt.getHeight() <= maxQualityHeight) {
                if (bestUnderCap == null
                        || fmt.getHeight() > bestUnderCap.getHeight()
                        || (fmt.getHeight() == bestUnderCap.getHeight() && fmt.getBitrate() > bestUnderCap.getBitrate())) {
                    bestUnderCap = fmt;
                }
            }
        }
        return bestUnderCap != null ? bestUnderCap : lowestOverall;
    }

    private MediaFormatStream pickLowestMuxed() {
        MediaFormatStream lowest = null;
        for (MediaFormatStream fmt : mFormats) {
            if (fmt == null || !fmt.isPlayableDirect() || !fmt.isMuxed()) continue;
            if (lowest == null || fmt.getBitrate() < lowest.getBitrate()) {
                lowest = fmt;
            }
        }
        return lowest;
    }

    public static boolean isValidHttps(String url) {
        return url != null && url.startsWith("https://");
    }
}
