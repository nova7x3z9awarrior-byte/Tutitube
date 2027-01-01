package io.github.aleixrodriala.sabr;

public final class SabrProtocolConfig {
    public static final int DEFAULT_MAX_OFFLINE_HEIGHT = 1080;
    public static final int DEFAULT_BUFFER_TARGET_MS = 15_000;
    public static final int MAX_RETRY_BACKOFF_MS = 8_000;

    private SabrProtocolConfig() {}
}
