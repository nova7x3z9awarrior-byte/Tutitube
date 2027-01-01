package com.liskovsoft.mediaserviceinterfaces.data;

import java.io.IOException;

import java.util.Locale;

public final class FeedException extends IOException {
    private final FeedErrorKind mKind;
    private final int mHttpStatusCode;
    private final String mErrorReason;

    public FeedException(FeedErrorKind kind, String message) {
        this(kind, 0, message, "", null);
    }

    public FeedException(FeedErrorKind kind, int httpStatusCode, String message) {
        this(kind, httpStatusCode, message, "", null);
    }

    public FeedException(FeedErrorKind kind, int httpStatusCode, String message, String errorReason) {
        this(kind, httpStatusCode, message, errorReason, null);
    }

    public FeedException(FeedErrorKind kind, int httpStatusCode, String message, Throwable cause) {
        this(kind, httpStatusCode, message, "", cause);
    }

    public FeedException(
            FeedErrorKind kind,
            int httpStatusCode,
            String message,
            String errorReason,
            Throwable cause
    ) {
        super(message, cause);
        mKind = kind != null ? kind : FeedErrorKind.UNKNOWN;
        mHttpStatusCode = httpStatusCode;
        mErrorReason = errorReason != null ? errorReason : "";
    }

    public FeedErrorKind getKind() { return mKind; }
    public int getHttpStatusCode() { return mHttpStatusCode; }
    public String getErrorReason() { return mErrorReason; }

    public boolean isInsufficientScope() {
        return isInsufficientScopeError(mHttpStatusCode, mErrorReason, getMessage());
    }

    public static boolean isInsufficientScopeError(int httpStatusCode, String errorReason, String message) {
        if (httpStatusCode != 403 && httpStatusCode != 0) {
            return false;
        }
        String r = errorReason != null ? errorReason.toLowerCase(Locale.US) : "";
        String m = message != null ? message.toLowerCase(Locale.US) : "";
        return r.contains("access_token_scope_insufficient")
                || r.contains("insufficient_scope")
                || r.contains("insufficientpermissions")
                || m.contains("insufficient authentication scopes")
                || m.contains("insufficient_scope")
                || m.contains("insufficient permission")
                || m.contains("scope_insufficient");
    }
}
