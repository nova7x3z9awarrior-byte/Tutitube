package com.liskovsoft.mediaserviceinterfaces;

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import java.io.IOException;

public interface ContentService {
    interface AuthTokenProvider {
        String getAccessToken();
    }

    MediaGroup getHomeFeed(boolean hideShorts) throws IOException;
    MediaGroup getSubscriptionsFeed(boolean hideShorts) throws IOException;
    MediaGroup getHistoryFeed() throws IOException;
    MediaGroup getWatchLaterFeed(boolean hideShorts) throws IOException;
    MediaGroup getPlaylistsFeed(boolean hideShorts) throws IOException;
    MediaGroup search(String query, boolean hideShorts) throws IOException;
    MediaGroup continueGroup(MediaGroup group, boolean hideShorts) throws IOException;
    MediaGroup continueGroup(String title, String nextPageKey, boolean hideShorts) throws IOException;
    void setAuthTokenProvider(AuthTokenProvider provider);
}
