package com.liskovsoft.youtubeapi.block;

import com.liskovsoft.mediaserviceinterfaces.SponsorBlockService;
import com.liskovsoft.mediaserviceinterfaces.data.SponsorSegment;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.youtubeapi.cache.SimpleLruCache;
import com.liskovsoft.youtubeapi.common.helpers.ServiceHttpClient;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Live SponsorBlock client backed by https://sponsor.ajay.app/api/skipSegments.
 */
public final class SponsorBlockServiceImpl implements SponsorBlockService {
    public static final String BASE_URL = "https://sponsor.ajay.app";
    public static final List<String> DEFAULT_CATEGORIES = Collections.unmodifiableList(Arrays.asList(
            "sponsor", "intro", "outro", "selfpromo", "interaction", "preview", "music_offtopic"
    ));

    private final ServiceHttpClient mHttpClient;
    private final SimpleLruCache<String, List<SponsorSegment>> mCache = new SimpleLruCache<>(64, 5 * 60_000L);

    public SponsorBlockServiceImpl(ServiceHttpClient httpClient) {
        mHttpClient = httpClient;
    }

    @Override
    public List<SponsorSegment> getSkipSegments(String videoId, List<String> categories) throws IOException {
        String cleanId = Helpers.sanitizeVideoId(videoId);
        if (cleanId == null) {
            throw new IOException("Invalid YouTube video ID");
        }
        List<String> resolvedCategories = Helpers.isNullOrEmpty(categories) ? DEFAULT_CATEGORIES : categories;
        String cacheKey = cleanId + "|" + resolvedCategories;
        long now = System.currentTimeMillis();
        List<SponsorSegment> cached = mCache.get(cacheKey, now);
        if (cached != null) {
            return cached;
        }

        String categoriesJson = new JSONArray(resolvedCategories).toString();
        String url = BASE_URL + "/api/skipSegments?videoID="
                + URLEncoder.encode(cleanId, "UTF-8")
                + "&categories=" + URLEncoder.encode(categoriesJson, "UTF-8");

        ServiceHttpClient.Response response = mHttpClient.get(url);
        if (response.code == 404) {
            List<SponsorSegment> empty = Collections.emptyList();
            mCache.put(cacheKey, empty, now);
            return empty;
        }
        if (!response.isSuccessful()) {
            throw new IOException("SponsorBlock HTTP " + response.code);
        }
        List<SponsorSegment> parsed = parseSegments(response.body);
        mCache.put(cacheKey, parsed, now);
        return parsed;
    }

    public static List<SponsorSegment> parseSegments(String json) throws IOException {
        if (Helpers.isNullOrBlank(json)) {
            return Collections.emptyList();
        }
        try {
            JSONArray array = new JSONArray(json);
            List<SponsorSegment> results = new ArrayList<>(array.length());
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.optJSONObject(i);
                if (obj == null) continue;
                JSONArray seg = obj.optJSONArray("segment");
                if (seg == null || seg.length() < 2) continue;
                long startMs = Math.round(seg.optDouble(0, 0.0) * 1000.0);
                long endMs = Math.round(seg.optDouble(1, 0.0) * 1000.0);
                results.add(new SponsorSegment(
                        obj.optString("UUID", ""),
                        obj.optString("category", "sponsor"),
                        obj.optString("actionType", "skip"),
                        startMs,
                        endMs,
                        obj.optInt("votes", 0),
                        obj.optInt("locked", 0) == 1
                ));
            }
            return Collections.unmodifiableList(results);
        } catch (JSONException ex) {
            throw new IOException("Invalid SponsorBlock JSON", ex);
        }
    }

    public static SponsorSegment findActiveSegment(List<SponsorSegment> segments, long positionMs) {
        if (Helpers.isNullOrEmpty(segments)) {
            return null;
        }
        for (SponsorSegment segment : segments) {
            if (segment != null && "skip".equals(segment.getActionType()) && segment.containsPosition(positionMs)) {
                return segment;
            }
        }
        return null;
    }
}
