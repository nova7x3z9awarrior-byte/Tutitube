package com.github.vkay94.dtpv;

public interface PlayerGestureListener {
    void onDoubleTapSeek(int deltaMs);

    void onSingleTapToggleControls();

    void onVerticalAdjust(boolean isLeftSide, float normalizedDelta);
}
