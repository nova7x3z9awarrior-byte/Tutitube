package com.liskovsoft.sharedtests;

import com.liskovsoft.sharedutils.helpers.Helpers;

/**
 * Shared test assertion and fixture helpers used across module unit tests.
 */
public final class TestHelpers {
    public static final String SAMPLE_VIDEO_ID = "dQw4w9WgXcQ";
    public static final String SAMPLE_WATCH_URL = "https://www.youtube.com/watch?v=" + SAMPLE_VIDEO_ID;

    private TestHelpers() {}

    public static boolean isValidSampleVideoId(String raw) {
        return SAMPLE_VIDEO_ID.equals(Helpers.sanitizeVideoId(raw));
    }
}
