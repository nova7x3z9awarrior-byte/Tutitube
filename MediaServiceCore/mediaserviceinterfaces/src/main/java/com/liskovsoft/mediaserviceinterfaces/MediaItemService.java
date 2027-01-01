package com.liskovsoft.mediaserviceinterfaces;

import com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo;

import java.io.IOException;

public interface MediaItemService {
    interface AuthTokenProvider {
        String getAccessToken();
    }

    interface VisitorDataProvider {
        String getVisitorData();
    }

    MediaItemFormatInfo getFormatInfo(String videoId) throws IOException;
    void setAuthTokenProvider(AuthTokenProvider provider);
    void setVisitorDataProvider(VisitorDataProvider provider);
}
