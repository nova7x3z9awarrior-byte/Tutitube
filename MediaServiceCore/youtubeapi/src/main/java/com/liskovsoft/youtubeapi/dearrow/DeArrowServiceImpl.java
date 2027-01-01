package com.liskovsoft.youtubeapi.dearrow;

import com.liskovsoft.mediaserviceinterfaces.DeArrowService;
import com.liskovsoft.mediaserviceinterfaces.data.DeArrowBranding;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.youtubeapi.cache.SimpleLruCache;
import com.liskovsoft.youtubeapi.common.helpers.ServiceHttpClient;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.net.URLEncoder;

/**
 * Live DeArrow branding client backed by https://sponsor.ajay.app/api/branding.
 */
public final class DeArrowServiceImpl implements DeArrowService {
    public static final String API_BASE_URL = "https://sponsor.ajay.app";
    public static final String THUMBNAIL_CDN_BASE = "https://dearrow-thumb.ajay.app";

    private final ServiceHttpClient mHttpClient;
    private final SimpleLruCache<String, DeArrowBranding> mCache = new SimpleLruCache<>(64, 10 * 60_000L);

    public DeArrowServiceImpl(ServiceHttpClient httpClient) {
        mHttpClient = httpClient;
    }

    @Override
    public DeArrowBranding getBranding(String videoId) throws IOException {
        String cleanId = Helpers.sanitizeVideoId(videoId);
        if (cleanId == null) {
            throw new IOException("Invalid YouTube video ID");
        }
        long now = System.currentTimeMillis();
        DeArrowBranding cached = mCache.get(cleanId, now);
        if (cached != null) {
            return cached;
        }

        String url = API_BASE_URL + "/api/branding?videoID=" + URLEncoder.encode(cleanId, "UTF-8");
        ServiceHttpClient.Response response = mHttpClient.get(url);
        if (response.code == 404) {
            return null;
        }
        if (!response.isSuccessful()) {
            throw new IOException("DeArrow HTTP " + response.code);
        }
        DeArrowBranding branding = parseBranding(cleanId, response.body);
        if (branding != null) {
            mCache.put(cleanId, branding, now);
        }
        return branding;
    }

    public static DeArrowBranding parseBranding(String videoId, String json) throws IOException {
        if (Helpers.isNullOrBlank(json)) {
            return null;
        }
        try {
            JSONObject obj = new JSONObject(json);
            String bestTitle = null;
            boolean locked = false;

            JSONObject titleWrapper = obj.optJSONObject("title");
            if (titleWrapper != null) {
                locked = titleWrapper.optBoolean("lock", false);
                JSONArray titles = titleWrapper.optJSONArray("titles");
                if (titles != null && titles.length() > 0) {
                    int bestVotes = Integer.MIN_VALUE;
                    for (int i = 0; i < titles.length(); i++) {
                        JSONObject item = titles.optJSONObject(i);
                        if (item == null) continue;
                        int votes = item.optInt("votes", 0);
                        String candidate = item.optString("title", "");
                        if (!candidate.isEmpty() && votes >= bestVotes) {
                            bestVotes = votes;
                            bestTitle = candidate;
                        }
                    }
                }
            }

            double randomTime = obj.optDouble("randomTime", 0.0);
            String thumbUrl = buildThumbnailUrl(videoId, randomTime);
            return new DeArrowBranding(videoId, bestTitle, thumbUrl, randomTime, locked);
        } catch (JSONException ex) {
            throw new IOException("Invalid DeArrow JSON", ex);
        }
    }

    public static String buildThumbnailUrl(String videoId, double timeSeconds) {
        if (Helpers.isNullOrBlank(videoId)) {
            return "";
        }
        return THUMBNAIL_CDN_BASE + "/api/v1/getThumbnail?videoID=" + videoId
                + "&time=" + String.format(java.util.Locale.US, "%.2f", Math.max(0.0, timeSeconds));
    }
}
