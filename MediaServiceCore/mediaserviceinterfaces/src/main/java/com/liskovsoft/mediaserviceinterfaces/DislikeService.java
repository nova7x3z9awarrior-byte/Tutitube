package com.liskovsoft.mediaserviceinterfaces;

import com.liskovsoft.mediaserviceinterfaces.data.DislikeData;

import java.io.IOException;

public interface DislikeService {
    DislikeData getDislikeData(String videoId) throws IOException;
}
