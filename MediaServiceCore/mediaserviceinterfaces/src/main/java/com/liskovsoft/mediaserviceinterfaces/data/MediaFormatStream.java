package com.liskovsoft.mediaserviceinterfaces.data;

/**
 * Metadata describing a single format entry from streamingData.formats or adaptiveFormats.
 * Unresolved cipher URLs are never exposed as playable direct URLs.
 */
public final class MediaFormatStream {
    private final int mItag;
    private final String mDirectUrl;
    private final String mMimeType;
    private final int mWidth;
    private final int mHeight;
    private final long mBitrate;
    private final boolean mIsMuxed;
    private final boolean mIsAudioOnly;
    private final boolean mIsCiphered;
    private final String mCipherType;
    private final boolean mHasNParam;

    public MediaFormatStream(
            int itag,
            String directUrl,
            String mimeType,
            int width,
            int height,
            long bitrate,
            boolean isMuxed,
            boolean isAudioOnly,
            boolean isCiphered,
            String cipherType,
            boolean hasNParam
    ) {
        mItag = itag;
        mDirectUrl = directUrl != null ? directUrl : "";
        mMimeType = mimeType != null ? mimeType : "";
        mWidth = Math.max(0, width);
        mHeight = Math.max(0, height);
        mBitrate = Math.max(0L, bitrate);
        mIsMuxed = isMuxed;
        mIsAudioOnly = isAudioOnly;
        mIsCiphered = isCiphered;
        mCipherType = cipherType != null ? cipherType : "";
        mHasNParam = hasNParam;
    }

    public int getItag() { return mItag; }
    public String getDirectUrl() { return mDirectUrl; }
    public String getMimeType() { return mMimeType; }
    public int getWidth() { return mWidth; }
    public int getHeight() { return mHeight; }
    public long getBitrate() { return mBitrate; }
    public boolean isMuxed() { return mIsMuxed; }
    public boolean isAudioOnly() { return mIsAudioOnly; }
    public boolean isCiphered() { return mIsCiphered; }
    public String getCipherType() { return mCipherType; }
    public boolean hasNParam() { return mHasNParam; }
    public boolean isPlayableDirect() { return !mIsCiphered && mDirectUrl.startsWith("https://"); }
}
