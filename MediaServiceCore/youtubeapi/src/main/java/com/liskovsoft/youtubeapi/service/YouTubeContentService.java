package com.liskovsoft.youtubeapi.service;

import com.liskovsoft.mediaserviceinterfaces.ContentService;
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.youtubeapi.common.helpers.ServiceHttpClient;
import com.liskovsoft.youtubeapi.service.internal.InnerTubeConfig;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * InnerTube browse/search client with Shorts filtering support.
 */
public final class YouTubeContentService implements ContentService {
    private final ServiceHttpClient mHttpClient;

    public YouTubeContentService(ServiceHttpClient httpClient) {
        mHttpClient = httpClient;
    }

    @Override
    public MediaGroup getHomeFeed(boolean hideShorts) throws IOException {
        return fetchBrowse("Home", InnerTubeConfig.BROWSE_ID_HOME, null, hideShorts);
    }

    @Override
    public MediaGroup getSubscriptionsFeed(boolean hideShorts) throws IOException {
        return fetchBrowse("Subscriptions", InnerTubeConfig.BROWSE_ID_SUBSCRIPTIONS, null, hideShorts);
    }

    @Override
    public MediaGroup getHistoryFeed() throws IOException {
        return fetchBrowse("History", InnerTubeConfig.BROWSE_ID_HISTORY, null, false);
    }

    @Override
    public MediaGroup search(String query, boolean hideShorts) throws IOException {
        if (Helpers.isNullOrBlank(query)) {
            throw new IOException("Search query cannot be blank");
        }
        try {
            String requestJson = InnerTubeConfig.buildSearchRequest(query.trim()).toString();
            ServiceHttpClient.Response response = mHttpClient.postJson(InnerTubeConfig.SEARCH_URL, requestJson);
            if (!response.isSuccessful()) {
                throw new IOException("InnerTube search HTTP " + response.code);
            }
            return parseMediaGroup("Search", response.body, hideShorts);
        } catch (JSONException ex) {
            throw new IOException("Failed to build search request", ex);
        }
    }

    @Override
    public MediaGroup continueGroup(MediaGroup group, boolean hideShorts) throws IOException {
        if (group == null || !group.hasNextPage()) {
            return new MediaGroup(group != null ? group.getTitle() : "", new ArrayList<>(), null);
        }
        return fetchBrowse(group.getTitle(), null, group.getNextPageKey(), hideShorts);
    }

    private MediaGroup fetchBrowse(String title, String browseId, String continuation, boolean hideShorts) throws IOException {
        try {
            String requestJson = InnerTubeConfig.buildBrowseRequest(browseId, continuation).toString();
            ServiceHttpClient.Response response = mHttpClient.postJson(InnerTubeConfig.BROWSE_URL, requestJson);
            if (!response.isSuccessful()) {
                throw new IOException("InnerTube browse HTTP " + response.code);
            }
            return parseMediaGroup(title, response.body, hideShorts);
        } catch (JSONException ex) {
            throw new IOException("Failed to build browse request", ex);
        }
    }

    public static MediaGroup parseMediaGroup(String title, String json, boolean hideShorts) throws IOException {
        List<MediaItem> items = new ArrayList<>();
        String nextPageKey = null;
        if (Helpers.isNullOrBlank(json)) {
            return new MediaGroup(title, items, null);
        }
        try {
            JSONObject root = new JSONObject(json);
            nextPageKey = collectVideoRenderers(root, items, hideShorts);
            return new MediaGroup(title, items, nextPageKey);
        } catch (JSONException ex) {
            throw new IOException("Invalid InnerTube feed JSON", ex);
        }
    }

    public static List<MediaItem> filterShorts(List<MediaItem> source, boolean hideShorts) {
        if (!hideShorts || Helpers.isNullOrEmpty(source)) {
            return source;
        }
        List<MediaItem> filtered = new ArrayList<>(source.size());
        for (MediaItem item : source) {
            if (item != null && !item.isShort()) {
                filtered.add(item);
            }
        }
        return filtered;
    }

    private static String collectVideoRenderers(Object node, List<MediaItem> out, boolean hideShorts) {
        String continuation = null;
        if (node instanceof JSONObject) {
            JSONObject obj = (JSONObject) node;
            JSONObject videoRenderer = obj.optJSONObject("videoRenderer");
            if (videoRenderer != null) {
                MediaItem item = parseVideoRenderer(videoRenderer);
                if (item != null && (!hideShorts || !item.isShort())) {
                    out.add(item);
                }
                return null;
            }
            JSONObject contItem = obj.optJSONObject("continuationItemRenderer");
            if (contItem != null) {
                JSONObject endpoint = contItem.optJSONObject("continuationEndpoint");
                if (endpoint != null) {
                    JSONObject command = endpoint.optJSONObject("continuationCommand");
                    if (command != null) {
                        continuation = command.optString("token", null);
                    }
                }
            }
            JSONArray names = obj.names();
            if (names != null) {
                for (int i = 0; i < names.length(); i++) {
                    String key = names.optString(i);
                    String found = collectVideoRenderers(obj.opt(key), out, hideShorts);
                    if (continuation == null && found != null) {
                        continuation = found;
                    }
                }
            }
        } else if (node instanceof JSONArray) {
            JSONArray arr = (JSONArray) node;
            for (int i = 0; i < arr.length(); i++) {
                String found = collectVideoRenderers(arr.opt(i), out, hideShorts);
                if (continuation == null && found != null) {
                    continuation = found;
                }
            }
        }
        return continuation;
    }

    private static MediaItem parseVideoRenderer(JSONObject vr) {
        String videoId = vr.optString("videoId", "");
        if (videoId.isEmpty()) {
            return null;
        }
        String title = extractText(vr.optJSONObject("title"));
        String author = extractText(vr.optJSONObject("ownerText"));
        String published = extractText(vr.optJSONObject("publishedTimeText"));
        String lengthText = extractText(vr.optJSONObject("lengthText"));
        long durationMs = parseLengthToMs(lengthText);
        String thumbUrl = extractBestThumbnail(vr.optJSONObject("thumbnail"));
        boolean isLive = lengthText.isEmpty() && vr.optJSONArray("badges") != null
                && vr.optJSONArray("badges").toString().contains("LIVE");

        return new MediaItem(
                videoId,
                title,
                author,
                "",
                thumbUrl,
                durationMs,
                0L,
                published,
                MediaItem.TYPE_VIDEO,
                isLive
        );
    }

    private static String extractText(JSONObject textObj) {
        if (textObj == null) return "";
        String simple = textObj.optString("simpleText", "");
        if (!simple.isEmpty()) return simple;
        JSONArray runs = textObj.optJSONArray("runs");
        if (runs == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < runs.length(); i++) {
            JSONObject run = runs.optJSONObject(i);
            if (run != null) sb.append(run.optString("text", ""));
        }
        return sb.toString();
    }

    private static String extractBestThumbnail(JSONObject thumbObj) {
        if (thumbObj == null) return "";
        JSONArray list = thumbObj.optJSONArray("thumbnails");
        if (list == null || list.length() == 0) return "";
        JSONObject last = list.optJSONObject(list.length() - 1);
        return last != null ? last.optString("url", "") : "";
    }

    private static long parseLengthToMs(String lengthText) {
        if (Helpers.isNullOrBlank(lengthText) || !lengthText.contains(":")) {
            return 0L;
        }
        String[] parts = lengthText.trim().split(":");
        long seconds = 0L;
        for (String part : parts) {
            try {
                seconds = seconds * 60L + Long.parseLong(part);
            } catch (NumberFormatException ignored) {
                return 0L;
            }
        }
        return seconds * 1000L;
    }
}
