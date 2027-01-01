package com.r0adkll.slidr.model;

public final class SlidrConfig {
    private final SlidrPosition mPosition;
    private final float mDistanceThreshold;
    private final float mVelocityThresholdPxPerSec;
    private final float mScrimStartAlpha;

    public SlidrConfig() {
        this(SlidrPosition.VERTICAL, 0.35f, 1200f, 0.8f);
    }

    public SlidrConfig(
            SlidrPosition position,
            float distanceThreshold,
            float velocityThresholdPxPerSec,
            float scrimStartAlpha
    ) {
        mPosition = position != null ? position : SlidrPosition.VERTICAL;
        mDistanceThreshold = Math.max(0.1f, Math.min(0.9f, distanceThreshold));
        mVelocityThresholdPxPerSec = Math.max(200f, velocityThresholdPxPerSec);
        mScrimStartAlpha = Math.max(0f, Math.min(1f, scrimStartAlpha));
    }

    public SlidrPosition getPosition() {
        return mPosition;
    }

    public float getDistanceThreshold() {
        return mDistanceThreshold;
    }

    public float getVelocityThresholdPxPerSec() {
        return mVelocityThresholdPxPerSec;
    }

    public float getScrimStartAlpha() {
        return mScrimStartAlpha;
    }
}
