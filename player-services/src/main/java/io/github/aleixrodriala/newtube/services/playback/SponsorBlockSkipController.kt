package io.github.aleixrodriala.newtube.services.playback

import com.liskovsoft.mediaserviceinterfaces.data.SponsorSegment
import com.liskovsoft.youtubeapi.block.SponsorBlockServiceImpl

/**
 * Coordinates automatic SponsorBlock segment skipping while preventing duplicate seek loops.
 */
class SponsorBlockSkipController {
    private var currentVideoId: String? = null
    private var segments: List<SponsorSegment> = emptyList()
    private val skippedUuids = HashSet<String>()

    fun loadSegments(videoId: String?, newSegments: List<SponsorSegment>) {
        if (videoId != currentVideoId) {
            skippedUuids.clear()
            currentVideoId = videoId
        }
        segments = newSegments
    }

    fun clear() {
        currentVideoId = null
        segments = emptyList()
        skippedUuids.clear()
    }

    fun checkPositionForSkip(positionMs: Long, enabled: Boolean): SponsorSegment? {
        if (!enabled || segments.isEmpty()) return null
        val match = SponsorBlockServiceImpl.findActiveSegment(segments, positionMs) ?: return null
        val key = match.uuid.ifEmpty { "${match.category}_${match.startMs}_${match.endMs}" }
        if (!skippedUuids.add(key)) {
            return null
        }
        return match
    }

    fun getSegments(): List<SponsorSegment> = segments
}
