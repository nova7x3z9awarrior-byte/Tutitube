package io.github.aleixrodriala.sabr;

/**
 * Immutable representation of an adaptive video or audio stream format.
 */
public final class SabrStreamFormat {
    private final int mItag;
    private final String mMimeType;
    private final int mWidth;
    private final int mHeight;
    private final int mFps;
    private final int mBitrate;
    private final boolean mAudioOnly;
    private final boolean mAdaptive;

    public SabrStreamFormat(
            int itag,
            String mimeType,
            int width,
            int height,
            int fps,
            int bitrate,
            boolean audioOnly,
            boolean adaptive
    ) {
        mItag = itag;
        mMimeType = mimeType != null ? mimeType : "";
        mWidth = width;
        mHeight = height;
        mFps = fps;
        mBitrate = bitrate;
        mAudioOnly = audioOnly;
        mAdaptive = adaptive;
    }

    public int getItag() {
        return mItag;
    }

    public String getMimeType() {
        return mMimeType;
    }

    public int getWidth() {
        return mWidth;
    }

    public int getHeight() {
        return mHeight;
    }

    public int getFps() {
        return mFps;
    }

    public int getBitrate() {
        return mBitrate;
    }

    public boolean isAudioOnly() {
        return mAudioOnly;
    }

    public boolean isAdaptive() {
        return mAdaptive;
    }

    public String getLabel() {
        if (mAudioOnly) {
            return (mBitrate / 1000) + " kbps audio";
        }
        return mHeight + "p" + (mFps > 30 ? mFps : "");
    }
}
