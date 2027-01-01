package com.liskovsoft.youtubeapi.service.internal;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * YouTube InnerTube v1 endpoint constants and JSON request context builders.
 */
public final class InnerTubeConfig {
    public static final String INNERTUBE_BASE = "https://www.youtube.com/youtubei/v1";
    public static final String BROWSE_URL = INNERTUBE_BASE + "/browse";
    public static final String SEARCH_URL = INNERTUBE_BASE + "/search";
    public static final String PLAYER_URL = INNERTUBE_BASE + "/player";
    public static final String NEXT_URL = INNERTUBE_BASE + "/next";
    public static final String OAUTH_DEVICE_CODE_URL = "https://oauth2.googleapis.com/device/code";
    public static final String OAUTH_SCOPE = "https://www.googleapis.com/auth/youtube";

    public static final String BROWSE_ID_HOME = "FEwhat_to_watch";
    public static final String BROWSE_ID_SUBSCRIPTIONS = "FEsubscriptions";
    public static final String BROWSE_ID_HISTORY = "FEhistory";

    private InnerTubeConfig() {}

    public static JSONObject buildClientContext(String hl, String gl) throws JSONException {
        JSONObject client = new JSONObject();
        client.put("clientName", "WEB");
        client.put("clientVersion", "2.20250101.00.00");
        client.put("hl", hl != null && !hl.isEmpty() ? hl : "en");
        client.put("gl", gl != null && !gl.isEmpty() ? gl : "US");

        JSONObject context = new JSONObject();
        context.put("client", client);
        return context;
    }

    public static JSONObject buildBrowseRequest(String browseId, String continuation) throws JSONException {
        JSONObject body = new JSONObject();
        body.put("context", buildClientContext("en", "US"));
        if (continuation != null && !continuation.isEmpty()) {
            body.put("continuation", continuation);
        } else {
            body.put("browseId", browseId);
        }
        return body;
    }

    public static JSONObject buildSearchRequest(String query) throws JSONException {
        JSONObject body = new JSONObject();
        body.put("context", buildClientContext("en", "US"));
        body.put("query", query);
        return body;
    }

    public static JSONObject buildPlayerRequest(String videoId) throws JSONException {
        JSONObject body = new JSONObject();
        body.put("context", buildClientContext("en", "US"));
        body.put("videoId", videoId);
        return body;
    }
}
