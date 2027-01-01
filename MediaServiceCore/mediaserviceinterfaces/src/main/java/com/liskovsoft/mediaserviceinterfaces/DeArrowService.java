package com.liskovsoft.mediaserviceinterfaces;

import com.liskovsoft.mediaserviceinterfaces.data.DeArrowBranding;

import java.io.IOException;

public interface DeArrowService {
    DeArrowBranding getBranding(String videoId) throws IOException;
}
