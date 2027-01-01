package com.liskovsoft.mediaserviceinterfaces.data;

public final class AuthPollResult {
    public enum Status {
        SUCCESS,
        PENDING,
        SLOW_DOWN,
        ACCESS_DENIED,
        EXPIRED_TOKEN,
        ERROR
    }

    private final Status mStatus;
    private final TokenResponse mTokenResponse;
    private final String mErrorCode;
    private final String mErrorMessage;

    private AuthPollResult(
            Status status,
            TokenResponse tokenResponse,
            String errorCode,
            String errorMessage
    ) {
        mStatus = status;
        mTokenResponse = tokenResponse;
        mErrorCode = errorCode != null ? errorCode : "";
        mErrorMessage = errorMessage != null ? errorMessage : "";
    }

    public static AuthPollResult success(TokenResponse tokenResponse) {
        return new AuthPollResult(Status.SUCCESS, tokenResponse, "", "");
    }

    public static AuthPollResult pending() {
        return new AuthPollResult(Status.PENDING, null, "authorization_pending", "Waiting for authorization");
    }

    public static AuthPollResult slowDown() {
        return new AuthPollResult(Status.SLOW_DOWN, null, "slow_down", "Polling slowed down by server");
    }

    public static AuthPollResult accessDenied(String message) {
        return new AuthPollResult(Status.ACCESS_DENIED, null, "access_denied", message);
    }

    public static AuthPollResult expiredToken(String message) {
        return new AuthPollResult(Status.EXPIRED_TOKEN, null, "expired_token", message);
    }

    public static AuthPollResult error(String code, String message) {
        return new AuthPollResult(Status.ERROR, null, code, message);
    }

    public Status getStatus() { return mStatus; }
    public TokenResponse getTokenResponse() { return mTokenResponse; }
    public String getErrorCode() { return mErrorCode; }
    public String getErrorMessage() { return mErrorMessage; }
}
