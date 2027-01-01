package io.github.aleixrodriala.sabr;

import java.util.List;

/**
 * Selects the highest suitable video or audio stream within user quality bounds.
 */
public final class SabrFormatSelector {
    private SabrFormatSelector() {}

    public static SabrStreamFormat selectBestVideo(List<SabrStreamFormat> formats, int maxHeight) {
        if (formats == null || formats.isEmpty()) {
            return null;
        }
        SabrStreamFormat best = null;
        for (SabrStreamFormat format : formats) {
            if (format == null || format.isAudioOnly()) {
                continue;
            }
            if (format.getHeight() > maxHeight) {
                continue;
            }
            if (best == null
                    || format.getHeight() > best.getHeight()
                    || (format.getHeight() == best.getHeight() && format.getBitrate() > best.getBitrate())) {
                best = format;
            }
        }
        return best;
    }

    public static SabrStreamFormat selectBestAudio(List<SabrStreamFormat> formats) {
        if (formats == null || formats.isEmpty()) {
            return null;
        }
        SabrStreamFormat best = null;
        for (SabrStreamFormat format : formats) {
            if (format == null || !format.isAudioOnly()) {
                continue;
            }
            if (best == null || format.getBitrate() > best.getBitrate()) {
                best = format;
            }
        }
        return best;
    }
}
