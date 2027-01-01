package com.liskovsoft.mediaserviceinterfaces;

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;

import java.io.IOException;

public interface ContentService {
    MediaGroup getHomeFeed(boolean hideShorts) throws IOException;

    MediaGroup getSubscriptionsFeed(boolean hideShorts) throws IOException;

    MediaGroup getHistoryFeed() throws IOException;

    MediaGroup search(String query, boolean hideShorts) throws IOException;

    MediaGroup continueGroup(MediaGroup group, boolean hideShorts) throws IOException;
}
