package com.github.vkay94.dtpv;

/**
 * Allocation-free reducer tracking cumulative left/right double-tap seek deltas.
 */
public final class DoubleTapGestureState {
    public enum Direction {
        NONE,
        REWIND,
        FORWARD
    }

    private final DoubleTapConfig mConfig;
    private Direction mDirection = Direction.NONE;
    private int mAccumulatedMs = 0;
    private long mLastTapTimestampMs = 0L;

    public DoubleTapGestureState(DoubleTapConfig config) {
        mConfig = config != null ? config : new DoubleTapConfig();
    }

    public int onTap(float normalizedX, long timestampMs) {
        float halfDead = mConfig.getCenterDeadZoneFraction() / 2f;
        Direction tapDirection;
        if (normalizedX < 0.5f - halfDead) {
            tapDirection = Direction.REWIND;
        } else if (normalizedX > 0.5f + halfDead) {
            tapDirection = Direction.FORWARD;
        } else {
            reset();
            return 0;
        }

        boolean withinWindow = (timestampMs - mLastTapTimestampMs) <= mConfig.getDoubleTapWindowMs();
        if (withinWindow && tapDirection == mDirection) {
            mAccumulatedMs += tapDirection == Direction.FORWARD
                    ? mConfig.getSeekStepMs()
                    : -mConfig.getSeekStepMs();
        } else {
            mDirection = tapDirection;
            mAccumulatedMs = tapDirection == Direction.FORWARD
                    ? mConfig.getSeekStepMs()
                    : -mConfig.getSeekStepMs();
        }
        mLastTapTimestampMs = timestampMs;
        return mAccumulatedMs;
    }

    public Direction getDirection() {
        return mDirection;
    }

    public int getAccumulatedMs() {
        return mAccumulatedMs;
    }

    public void reset() {
        mDirection = Direction.NONE;
        mAccumulatedMs = 0;
        mLastTapTimestampMs = 0L;
    }
}
