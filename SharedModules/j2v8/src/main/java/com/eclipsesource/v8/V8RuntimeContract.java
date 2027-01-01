package com.eclipsesource.v8;

/**
 * Pure-Java evaluation contract for player signature/nsig scripts.
 * Avoids native .so binaries in Part 1 so builds remain portable across ABIs.
 */
public interface V8RuntimeContract {
    boolean isAvailable();

    String getEngineLabel();

    String evaluateString(String script);

    void release();
}
