package com.liskovsoft.mediaserviceinterfaces;

import com.liskovsoft.mediaserviceinterfaces.data.SponsorSegment;

import java.io.IOException;
import java.util.List;

public interface SponsorBlockService {
    List<SponsorSegment> getSkipSegments(String videoId, List<String> categories) throws IOException;
}
