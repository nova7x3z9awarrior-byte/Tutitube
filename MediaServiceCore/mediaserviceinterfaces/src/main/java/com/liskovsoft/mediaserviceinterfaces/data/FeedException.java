package com.liskovsoft.mediaserviceinterfaces.data;

import java.io.IOException;

public final class FeedException extends IOException {
    private final FeedErrorKind mKind;
    private final int mHttpStatusCode;

    public FeedException(FeedErrorKind kind, String message) {
        this(kind, 0, message, null);
    }

    public FeedException(FeedErrorKind kind, int httpStatusCode, String message) {
        this(kind, httpStatusCode, message, null);
    }

    public FeedException(FeedErrorKind kind, int httpStatusCode, String message, Throwable cause) {
        super(message, cause);
        mKind = kind != null ? kind : FeedErrorKind.UNKNOWN;
        mHttpStatusCode = httpStatusCode;
    }

    public FeedErrorKind getKind() { return mKind; }
    public int getHttpStatusCode() { return mHttpStatusCode; }
}
