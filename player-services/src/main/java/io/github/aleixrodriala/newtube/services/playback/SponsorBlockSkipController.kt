package io.github.aleixrodriala.newtube.services.playback

import com.liskovsoft.mediaserviceinterfaces.data.SponsorSegment

/**
 * Coordinates automatic SponsorBlock segment skipping while preventing duplicate seek loops.
 */
class SponsorBlockSkipController {
    private var currentVideoId: String? = null
    private var segments: List<SponsorSegment> = emptyList()
    private val skippedKeys = HashSet<String>()

    fun loadSegments(videoId: String?, newSegments: List<SponsorSegment>) {
        if (videoId != currentVideoId) {
            skippedKeys.clear()
            currentVideoId = videoId
        }
        segments = newSegments
    }

    fun clear() {
        currentVideoId = null
        segments = emptyList()
        skippedKeys.clear()
    }

    fun checkPositionForSkip(positionMs: Long, enabled: Boolean): SponsorSegment? {
        if (!enabled || segments.isEmpty()) return null
        val match = findActiveSegment(segments, positionMs) ?: return null
        val key = "${match.category.orEmpty()}_${match.startMs}_${match.endMs}"
        if (!skippedKeys.add(key)) {
            return null
        }
        return match
    }

    fun getSegments(): List<SponsorSegment> = segments

    companion object {
        fun findActiveSegment(segments: List<SponsorSegment>, positionMs: Long): SponsorSegment? {
            for (seg in segments) {
                val start = seg.startMs
                val end = seg.endMs
                if (end > start && positionMs >= start && positionMs < end) {
                    return seg
                }
            }
            return null
        }
    }
}
