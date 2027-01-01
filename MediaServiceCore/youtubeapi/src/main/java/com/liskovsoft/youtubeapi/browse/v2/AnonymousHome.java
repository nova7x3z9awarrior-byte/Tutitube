package com.liskovsoft.youtubeapi.browse.v2;

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem;
import com.liskovsoft.sharedutils.mylogger.Log;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * Resolves anonymous Home content in parallel across YouTube's official topic hub channels
 * (Music, Gaming, News, Sports) when anonymous FEwhat_to_watch returns an empty shell,
 * mirroring MediaServiceCore's AnonymousHome strategy.
 */
public final class AnonymousHome {
    private static final String TAG = "AnonymousHome";
    private static final long TOPIC_TIMEOUT_SECONDS = 12L;

    public static final String TOPIC_MUSIC_ID = "UC-9-kyTW8ZkZNDHQJ6FgpwQ";
    public static final String TOPIC_GAMING_ID = "UCOpNcN46UbXVtpKMrmU4Abg";
    public static final String TOPIC_NEWS_ID = "UCYfdidRxbB8Qhf0Nx7ioOYw";
    public static final String TOPIC_SPORTS_ID = "UCEgdi0XIXXZ-qJOFPf4JSKw";

    public static final String SOURCE_LABEL = "Explore Topics";

    public interface TopicFetcher {
        MediaGroup fetchTopic(String topicTitle, String browseId, boolean hideShorts) throws IOException;
    }

    private static final String[][] TOPICS = {
            {"Music", TOPIC_MUSIC_ID},
            {"Gaming", TOPIC_GAMING_ID},
            {"News", TOPIC_NEWS_ID},
            {"Sports", TOPIC_SPORTS_ID},
    };

    private volatile MediaGroup mCachedGroup;
    private volatile boolean mCachedHideShorts;
    private volatile int mLastAuthSignature;

    public void watchAccountChanges(int authSignature) {
        if (authSignature != mLastAuthSignature) {
            mLastAuthSignature = authSignature;
            invalidate();
        }
    }

    public void invalidate() {
        mCachedGroup = null;
    }

    public MediaGroup resolve(TopicFetcher fetcher, boolean hideShorts, boolean forceRefresh) {
        MediaGroup cached = mCachedGroup;
        if (!forceRefresh && cached != null && mCachedHideShorts == hideShorts && !cached.getItems().isEmpty()) {
            return cached;
        }

        ExecutorService pool = Executors.newFixedThreadPool(TOPICS.length, r -> {
            Thread t = new Thread(r, "AnonymousHomeTopic");
            t.setDaemon(true);
            return t;
        });

        List<List<MediaItem>> topicBuckets = new ArrayList<>(TOPICS.length);
        try {
            List<Callable<MediaGroup>> tasks = new ArrayList<>(TOPICS.length);
            for (String[] topic : TOPICS) {
                final String name = topic[0];
                final String browseId = topic[1];
                tasks.add(() -> fetcher.fetchTopic(name, browseId, hideShorts));
            }

            List<Future<MediaGroup>> futures = pool.invokeAll(tasks, TOPIC_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            for (int i = 0; i < futures.size(); i++) {
                Future<MediaGroup> future = futures.get(i);
                if (future.isCancelled()) {
                    Log.w(TAG, "Topic feed timed out: " + TOPICS[i][0]);
                    continue;
                }
                try {
                    MediaGroup group = future.get();
                    if (group != null && !group.getItems().isEmpty()) {
                        topicBuckets.add(group.getItems());
                    }
                } catch (Exception ex) {
                    Log.w(TAG, "Topic feed failed (" + TOPICS[i][0] + "): " + ex.getMessage());
                }
            }
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            Log.w(TAG, "AnonymousHome parallel resolve interrupted");
        } finally {
            pool.shutdownNow();
        }

        List<MediaItem> merged = interleaveUnique(topicBuckets);
        MediaGroup result = new MediaGroup(
                merged.isEmpty() ? "Home" : SOURCE_LABEL,
                merged,
                null
        );
        if (!merged.isEmpty()) {
            mCachedGroup = result;
            mCachedHideShorts = hideShorts;
        }
        Log.i(TAG, "Resolved anonymous topic fallback: buckets=" + topicBuckets.size() + " items=" + merged.size());
        return result;
    }

    /**
     * Interleaves topic lists round-robin while deduplicating by videoId so the feed stays balanced.
     */
    public static List<MediaItem> interleaveUnique(List<List<MediaItem>> buckets) {
        List<MediaItem> out = new ArrayList<>();
        Set<String> seenIds = new HashSet<>();
        int maxLen = 0;
        for (List<MediaItem> bucket : buckets) {
            if (bucket != null && bucket.size() > maxLen) {
                maxLen = bucket.size();
            }
        }
        for (int index = 0; index < maxLen; index++) {
            for (List<MediaItem> bucket : buckets) {
                if (bucket != null && index < bucket.size()) {
                    MediaItem item = bucket.get(index);
                    if (item != null && !item.getVideoId().isEmpty() && seenIds.add(item.getVideoId())) {
                        out.add(item);
                    }
                }
            }
        }
        return out;
    }
}
