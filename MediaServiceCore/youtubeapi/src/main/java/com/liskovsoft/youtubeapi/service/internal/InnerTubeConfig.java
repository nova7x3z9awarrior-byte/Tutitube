package com.liskovsoft.youtubeapi.service.internal;

import org.json.JSONException;
import org.json.JSONObject;
import java.util.HashMap;
import java.util.Map;

/**
 * YouTube InnerTube v1 endpoint constants, client headers, and JSON request context builders.
 */
public final class InnerTubeConfig {
    public static final String INNERTUBE_ORIGIN = "https://www.youtube.com";
    public static final String INNERTUBE_BASE = INNERTUBE_ORIGIN + "/youtubei/v1";
    public static final String BROWSE_URL = INNERTUBE_BASE + "/browse";
    public static final String SEARCH_URL = INNERTUBE_BASE + "/search";
    public static final String PLAYER_URL = INNERTUBE_BASE + "/player";
    public static final String NEXT_URL = INNERTUBE_BASE + "/next";
    public static final String VISITOR_ID_URL = INNERTUBE_BASE + "/visitor_id";

    public static final String OAUTH_DEVICE_CODE_URL = "https://oauth2.googleapis.com/device/code";
    public static final String OAUTH_TOKEN_URL = "https://oauth2.googleapis.com/token";
    public static final String OAUTH_USERINFO_URL = "https://www.googleapis.com/oauth2/v3/userinfo";
    public static final String OAUTH_SCOPE = "https://www.googleapis.com/auth/youtube";
    public static final String OAUTH_SCOPE_READONLY = "https://www.googleapis.com/auth/youtube.readonly";
    public static final String OAUTH_SCOPE_FORCE_SSL = "https://www.googleapis.com/auth/youtube.force-ssl";
    public static final String OAUTH_SCOPES = OAUTH_SCOPE + " openid email profile";

    public static final String CLIENT_NAME_WEB = "WEB";
    public static final String CLIENT_NAME_ID_WEB = "1";
    public static final String CLIENT_VERSION_WEB = "2.20260101.01.00";

    public static final String CLIENT_NAME_TVHTML5 = "TVHTML5";
    public static final String CLIENT_NAME_ID_TVHTML5 = "7";
    public static final String CLIENT_VERSION_TVHTML5 = "7.20260101.14.00";

    public static final String BROWSE_ID_HOME = "FEwhat_to_watch";
    public static final String BROWSE_ID_TRENDING = "FEtrending";
    public static final String BROWSE_ID_SUBSCRIPTIONS = "FEsubscriptions";
    public static final String BROWSE_ID_HISTORY = "FEhistory";
    public static final String BROWSE_ID_WATCH_LATER = "VLWL";
    public static final String BROWSE_ID_PLAYLISTS = "FEplaylist_aggregation";

    private InnerTubeConfig() {}

    public static Map<String, String> buildHeaders(String visitorData, String bearerToken) {
        boolean useTvClient = bearerToken != null && !bearerToken.isEmpty();
        return buildHeaders(visitorData, bearerToken, useTvClient);
    }

    public static Map<String, String> buildHeaders(String visitorData, String bearerToken, boolean useTvClient) {
        Map<String, String> headers = new HashMap<>();
        headers.put("Origin", INNERTUBE_ORIGIN);
        headers.put("Referer", INNERTUBE_ORIGIN + "/");
        headers.put("X-YouTube-Client-Name", useTvClient ? CLIENT_NAME_ID_TVHTML5 : CLIENT_NAME_ID_WEB);
        headers.put("X-YouTube-Client-Version", useTvClient ? CLIENT_VERSION_TVHTML5 : CLIENT_VERSION_WEB);
        if (visitorData != null && !visitorData.isEmpty()) {
            headers.put("X-Goog-Visitor-Id", visitorData);
        }
        if (bearerToken != null && !bearerToken.isEmpty()) {
            headers.put("Authorization", "Bearer " + bearerToken);
        }
        return headers;
    }

    public static JSONObject buildClientContext(String hl, String gl) throws JSONException {
        return buildClientContext(hl, gl, null, false);
    }

    public static JSONObject buildClientContext(String hl, String gl, String visitorData) throws JSONException {
        return buildClientContext(hl, gl, visitorData, false);
    }

    public static JSONObject buildClientContext(
            String hl,
            String gl,
            String visitorData,
            boolean useTvClient
    ) throws JSONException {
        JSONObject client = new JSONObject();
        client.put("clientName", useTvClient ? CLIENT_NAME_TVHTML5 : CLIENT_NAME_WEB);
        client.put("clientVersion", useTvClient ? CLIENT_VERSION_TVHTML5 : CLIENT_VERSION_WEB);
        client.put("hl", hl != null && !hl.isEmpty() ? hl : "en");
        client.put("gl", gl != null && !gl.isEmpty() ? gl : "US");
        if (visitorData != null && !visitorData.isEmpty()) {
            client.put("visitorData", visitorData);
        }

        JSONObject context = new JSONObject();
        context.put("client", client);
        return context;
    }

    public static JSONObject buildVisitorIdRequest() throws JSONException {
        JSONObject body = new JSONObject();
        body.put("context", buildClientContext("en", "US", null, false));
        return body;
    }

    public static JSONObject buildBrowseRequest(String browseId, String continuation) throws JSONException {
        return buildBrowseRequest(browseId, continuation, null, false);
    }

    public static JSONObject buildBrowseRequest(String browseId, String continuation, String visitorData) throws JSONException {
        return buildBrowseRequest(browseId, continuation, visitorData, false);
    }

    public static JSONObject buildBrowseRequest(
            String browseId,
            String continuation,
            String visitorData,
            boolean useTvClient
    ) throws JSONException {
        JSONObject body = new JSONObject();
        body.put("context", buildClientContext("en", "US", visitorData, useTvClient));
        if (continuation != null && !continuation.isEmpty()) {
            body.put("continuation", continuation);
        } else {
            body.put("browseId", browseId);
        }
        return body;
    }

    public static JSONObject buildSearchRequest(String query) throws JSONException {
        return buildSearchRequest(query, null);
    }

    public static JSONObject buildSearchRequest(String query, String visitorData) throws JSONException {
        JSONObject body = new JSONObject();
        body.put("context", buildClientContext("en", "US", visitorData));
        body.put("query", query);
        return body;
    }

    public static JSONObject buildPlayerRequest(String videoId) throws JSONException {
        JSONObject body = new JSONObject();
        body.put("context", buildClientContext("en", "US", null));
        body.put("videoId", videoId);
        return body;
    }
}
