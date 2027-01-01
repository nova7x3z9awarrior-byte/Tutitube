package com.github.vkay94.dtpv;

/**
 * Immutable configuration for touch player double-tap seek zones.
 */
public final class DoubleTapConfig {
    private final int mSeekStepMs;
    private final long mDoubleTapWindowMs;
    private final float mCenterDeadZoneFraction;

    public DoubleTapConfig() {
        this(10_000, 700L, 0.25f);
    }

    public DoubleTapConfig(int seekStepMs, long doubleTapWindowMs, float centerDeadZoneFraction) {
        mSeekStepMs = Math.max(1_000, seekStepMs);
        mDoubleTapWindowMs = Math.max(250L, doubleTapWindowMs);
        mCenterDeadZoneFraction = Math.max(0.1f, Math.min(0.6f, centerDeadZoneFraction));
    }

    public int getSeekStepMs() {
        return mSeekStepMs;
    }

    public long getDoubleTapWindowMs() {
        return mDoubleTapWindowMs;
    }

    public float getCenterDeadZoneFraction() {
        return mCenterDeadZoneFraction;
    }
}
