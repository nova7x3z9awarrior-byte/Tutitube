package com.liskovsoft.youtubeapi.service;

import com.liskovsoft.mediaserviceinterfaces.MediaItemService;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo;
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
 * InnerTube /player metadata and streaming manifest parser.
 */
public final class YouTubeMediaItemService implements MediaItemService {
    private final ServiceHttpClient mHttpClient;

    public YouTubeMediaItemService(ServiceHttpClient httpClient) {
        mHttpClient = httpClient;
    }

    @Override
    public MediaItemFormatInfo getFormatInfo(String videoId) throws IOException {
        String cleanId = Helpers.sanitizeVideoId(videoId);
        if (cleanId == null) {
            throw new IOException("Invalid YouTube video ID");
        }
        try {
            String requestJson = InnerTubeConfig.buildPlayerRequest(cleanId).toString();
            ServiceHttpClient.Response response = mHttpClient.postJson(InnerTubeConfig.PLAYER_URL, requestJson);
            if (!response.isSuccessful()) {
                throw new IOException("InnerTube player HTTP " + response.code);
            }
            return parseFormatInfo(cleanId, response.body);
        } catch (JSONException ex) {
            throw new IOException("Failed to build player request", ex);
        }
    }

    public static MediaItemFormatInfo parseFormatInfo(String videoId, String json) throws IOException {
        try {
            JSONObject root = new JSONObject(json);
            JSONObject details = root.optJSONObject("videoDetails");
            String title = details != null ? details.optString("title", "") : "";
            String author = details != null ? details.optString("author", "") : "";
            String description = details != null ? details.optString("shortDescription", "") : "";
            long lengthSeconds = details != null ? details.optLong("lengthSeconds", 0L) : 0L;
            boolean isLive = details != null && details.optBoolean("isLiveContent", false);

            JSONObject streaming = root.optJSONObject("streamingData");
            String hlsUrl = streaming != null ? streaming.optString("hlsManifestUrl", null) : null;
            String dashUrl = streaming != null ? streaming.optString("dashManifestUrl", null) : null;
            List<String> adaptiveUrls = new ArrayList<>();
            if (streaming != null) {
                JSONArray adaptive = streaming.optJSONArray("adaptiveFormats");
                if (adaptive != null) {
                    for (int i = 0; i < adaptive.length(); i++) {
                        JSONObject fmt = adaptive.optJSONObject(i);
                        if (fmt == null) continue;
                        String url = fmt.optString("url", "");
                        if (!url.isEmpty()) adaptiveUrls.add(url);
                    }
                }
            }

            return new MediaItemFormatInfo(
                    videoId,
                    title,
                    author,
                    description,
                    hlsUrl,
                    dashUrl,
                    lengthSeconds * 1000L,
                    isLive,
                    adaptiveUrls
            );
        } catch (JSONException ex) {
            throw new IOException("Invalid InnerTube player JSON", ex);
        }
    }
}
