package com.liskovsoft.mediaserviceinterfaces;

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import java.io.IOException;

public interface ContentService {
    interface AuthTokenProvider {
        String getAccessToken();
    }

    interface AuthFailureListener {
        void onInsufficientScopes(String endpoint, String reason);
        void onUnauthorized(String endpoint, String reason);
    }

    interface TokenRefreshHandler {
        /**
         * Attempts to refresh an expired access token once.
         * Returns a valid access token with sufficient YouTube scopes, or null if refresh fails
         * or reauthorization is required.
         */
        String refreshAccessToken();
    }

    MediaGroup getHomeFeed(boolean hideShorts) throws IOException;
    default MediaGroup getAnonymousHomeFeed(boolean hideShorts) throws IOException {
        return getHomeFeed(hideShorts);
    }
    MediaGroup getSubscriptionsFeed(boolean hideShorts) throws IOException;
    MediaGroup getHistoryFeed() throws IOException;
    MediaGroup getWatchLaterFeed(boolean hideShorts) throws IOException;
    MediaGroup getPlaylistsFeed(boolean hideShorts) throws IOException;
    MediaGroup search(String query, boolean hideShorts) throws IOException;
    MediaGroup continueGroup(MediaGroup group, boolean hideShorts) throws IOException;
    MediaGroup continueGroup(String title, String nextPageKey, boolean hideShorts) throws IOException;
    void setAuthTokenProvider(AuthTokenProvider provider);
    default void setAuthFailureListener(AuthFailureListener listener) {}
    default void setTokenRefreshHandler(TokenRefreshHandler handler) {}
}
