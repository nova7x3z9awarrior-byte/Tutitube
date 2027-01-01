package com.liskovsoft.mediaserviceinterfaces;

import com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo;

import java.io.IOException;

public interface MediaItemService {
    MediaItemFormatInfo getFormatInfo(String videoId) throws IOException;
}
