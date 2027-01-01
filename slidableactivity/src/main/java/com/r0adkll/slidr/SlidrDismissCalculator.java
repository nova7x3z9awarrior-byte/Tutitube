package com.r0adkll.slidr;

import com.r0adkll.slidr.model.SlidrConfig;

/**
 * Pure threshold math for smooth swipe-to-dismiss gestures without overdraw allocations.
 */
public final class SlidrDismissCalculator {
    private SlidrDismissCalculator() {}

    public static boolean shouldDismiss(
            float offsetPx,
            float containerSizePx,
            float velocityPxPerSec,
            SlidrConfig config
    ) {
        if (containerSizePx <= 0f || config == null) {
            return false;
        }
        float progress = Math.abs(offsetPx) / containerSizePx;
        return progress >= config.getDistanceThreshold()
                || Math.abs(velocityPxPerSec) >= config.getVelocityThresholdPxPerSec();
    }

    public static float computeScrimAlpha(float offsetPx, float containerSizePx, SlidrConfig config) {
        if (containerSizePx <= 0f || config == null) {
            return 0f;
        }
        float progress = Math.max(0f, Math.min(1f, Math.abs(offsetPx) / containerSizePx));
        return config.getScrimStartAlpha() * (1f - progress);
    }
}
