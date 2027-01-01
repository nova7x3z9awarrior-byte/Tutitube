package com.liskovsoft.youtubeapi.dislike;

import com.liskovsoft.mediaserviceinterfaces.DislikeService;
import com.liskovsoft.mediaserviceinterfaces.data.DislikeData;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.youtubeapi.cache.SimpleLruCache;
import com.liskovsoft.youtubeapi.common.helpers.ServiceHttpClient;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.net.URLEncoder;

/**
 * Live Return YouTube Dislike client backed by https://returnyoutubedislikeapi.com/votes.
 */
public final class ReturnYouTubeDislikeServiceImpl implements DislikeService {
    public static final String BASE_URL = "https://returnyoutubedislikeapi.com";

    private final ServiceHttpClient mHttpClient;
    private final SimpleLruCache<String, DislikeData> mCache = new SimpleLruCache<>(64, 10 * 60_000L);

    public ReturnYouTubeDislikeServiceImpl(ServiceHttpClient httpClient) {
        mHttpClient = httpClient;
    }

    @Override
    public DislikeData getDislikeData(String videoId) throws IOException {
        String cleanId = Helpers.sanitizeVideoId(videoId);
        if (cleanId == null) {
            throw new IOException("Invalid YouTube video ID");
        }
        long now = System.currentTimeMillis();
        DislikeData cached = mCache.get(cleanId, now);
        if (cached != null) {
            return cached;
        }

        String url = BASE_URL + "/votes?videoId=" + URLEncoder.encode(cleanId, "UTF-8");
        ServiceHttpClient.Response response = mHttpClient.get(url);
        if (!response.isSuccessful()) {
            throw new IOException("RYD HTTP " + response.code);
        }
        DislikeData data = parseVotes(response.body);
        mCache.put(cleanId, data, now);
        return data;
    }

    public static DislikeData parseVotes(String json) throws IOException {
        try {
            JSONObject obj = new JSONObject(json);
            return new DislikeData(
                    obj.optString("id", ""),
                    obj.optLong("likes", 0L),
                    obj.optLong("dislikes", 0L),
                    obj.optDouble("rating", 0.0),
                    obj.optLong("viewCount", 0L),
                    obj.optBoolean("deleted", false)
            );
        } catch (JSONException ex) {
            throw new IOException("Invalid RYD JSON", ex);
        }
    }
}
