package com.liskovsoft.mediaserviceinterfaces.data;

import java.util.Collections;
import java.util.List;

public final class MediaGroup {
    private final String mTitle;
    private final List<MediaItem> mItems;
    private final String mNextPageKey;

    public MediaGroup(String title, List<MediaItem> items, String nextPageKey) {
        mTitle = title != null ? title : "";
        mItems = items != null ? Collections.unmodifiableList(items) : Collections.emptyList();
        mNextPageKey = nextPageKey;
    }

    public String getTitle() { return mTitle; }
    public List<MediaItem> getItems() { return mItems; }
    public String getNextPageKey() { return mNextPageKey; }
    public boolean hasNextPage() { return mNextPageKey != null && !mNextPageKey.isEmpty(); }
}
