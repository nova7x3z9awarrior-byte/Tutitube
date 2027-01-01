package com.liskovsoft.youtubeapi.service;

import com.liskovsoft.mediaserviceinterfaces.ContentService;
import com.liskovsoft.mediaserviceinterfaces.data.FeedErrorKind;
import com.liskovsoft.mediaserviceinterfaces.data.FeedException;
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.youtubeapi.browse.v2.AnonymousHome;
import com.liskovsoft.youtubeapi.common.helpers.ServiceHttpClient;
import com.liskovsoft.youtubeapi.service.internal.InnerTubeConfig;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * InnerTube browse/search client supporting anonymous and authenticated feeds,
 * visitorData bootstrap, modern video renderers, deduplication, retry/backoff,
 * and structured error classification. Never logs auth tokens.
 */
public final class YouTubeContentService implements ContentService {
    private static final String TAG = "YouTubeContentService";
    private static final int MAX_TRANSIENT_RETRIES = 1;
    private static final long RETRY_BACKOFF_MS = 400L;

    public interface VisitorDataStore {
        String load();
        void save(String visitorData);
        void clear();
    }

    private final ServiceHttpClient mHttpClient;
    private final AnonymousHome mAnonymousHome = new AnonymousHome();
    private volatile String mVisitorData = "";
    private volatile AuthTokenProvider mAuthTokenProvider;
    private volatile AuthFailureListener mAuthFailureListener;
    private volatile TokenRefreshHandler mTokenRefreshHandler;
    private volatile VisitorDataStore mVisitorDataStore;
    private volatile int mLastAuthSignature = 0;

    public YouTubeContentService(ServiceHttpClient httpClient) {
        mHttpClient = httpClient;
    }

    @Override
    public void setAuthTokenProvider(AuthTokenProvider provider) {
        mAuthTokenProvider = provider;
    }

    @Override
    public void setAuthFailureListener(AuthFailureListener listener) {
        mAuthFailureListener = listener;
    }

    @Override
    public void setTokenRefreshHandler(TokenRefreshHandler handler) {
        mTokenRefreshHandler = handler;
    }

    public String getVisitorData() {
        return mVisitorData;
    }

    public void setVisitorDataStore(VisitorDataStore store) {
        mVisitorDataStore = store;
        if (store != null && Helpers.isNullOrBlank(mVisitorData)) {
            String persisted = store.load();
            if (!Helpers.isNullOrBlank(persisted)) {
                mVisitorData = persisted.trim();
            }
        }
    }

    public void invalidateHomeCache() {
        mAnonymousHome.invalidate();
        mVisitorData = "";
        VisitorDataStore store = mVisitorDataStore;
        if (store != null) {
            store.clear();
        }
    }

    @Override
    public MediaGroup getHomeFeed(boolean hideShorts) throws IOException {
        String token = currentAccessToken();
        boolean authenticated = !Helpers.isNullOrBlank(token);
        int authSig = authenticated ? token.hashCode() : 0;
        if (authSig != mLastAuthSignature) {
            mLastAuthSignature = authSig;
            mAnonymousHome.watchAccountChanges(authSig);
            if (!authenticated) {
                clearVisitorData();
            }
        }
        if (!authenticated) {
            return getAnonymousHomeFeed(hideShorts);
        }
        return getAuthenticatedHomeFeed(token, hideShorts);
    }

    /**
     * Strictly anonymous Home-feed path: never reads OAuth tokens and never sends Authorization headers.
     */
    @Override
    public MediaGroup getAnonymousHomeFeed(boolean hideShorts) throws IOException {
        ensureVisitorData();
        MediaGroup home = fetchBrowseAnonymous("Home", InnerTubeConfig.BROWSE_ID_HOME, null, hideShorts);
        // Mirror MediaServiceCore's AnonymousHome: when anonymous FEwhat_to_watch returns an empty shell,
        // fetch Music, Gaming, News, and Sports hub feeds in parallel and interleave unique items.
        if (home.getItems().isEmpty()) {
            Log.i(TAG, "Anonymous FEwhat_to_watch returned 0 items; resolving AnonymousHome topic hubs");
            MediaGroup topics = mAnonymousHome.resolve(
                    (topicTitle, browseId, shortsHidden) -> fetchBrowseAnonymous(topicTitle, browseId, null, shortsHidden),
                    hideShorts,
                    true
            );
            if (!topics.getItems().isEmpty()) {
                return topics;
            }
        }
        return home;
    }

    private MediaGroup getAuthenticatedHomeFeed(String token, boolean hideShorts) throws IOException {
        try {
            return fetchBrowseWithToken("Home", InnerTubeConfig.BROWSE_ID_HOME, null, hideShorts, token, true);
        } catch (FeedException ex) {
            if (ex.isInsufficientScope()) {
                Log.w(TAG, "Authenticated Home returned 403 insufficient scopes; notifying listener and falling back to anonymous Home");
                notifyInsufficientScopes(InnerTubeConfig.BROWSE_ID_HOME, ex.getMessage());
                clearVisitorData();
                return getAnonymousHomeFeed(hideShorts);
            }
            if (ex.getHttpStatusCode() == 401) {
                String refreshed = tryRefreshToken();
                if (!Helpers.isNullOrBlank(refreshed)) {
                    try {
                        return fetchBrowseWithToken("Home", InnerTubeConfig.BROWSE_ID_HOME, null, hideShorts, refreshed, true);
                    } catch (FeedException retryEx) {
                        if (retryEx.isInsufficientScope()) {
                            notifyInsufficientScopes(InnerTubeConfig.BROWSE_ID_HOME, retryEx.getMessage());
                            clearVisitorData();
                            return getAnonymousHomeFeed(hideShorts);
                        }
                        if (retryEx.getHttpStatusCode() == 401) {
                            notifyUnauthorized(InnerTubeConfig.BROWSE_ID_HOME, retryEx.getMessage());
                            clearVisitorData();
                            return getAnonymousHomeFeed(hideShorts);
                        }
                        throw retryEx;
                    }
                }
                notifyUnauthorized(InnerTubeConfig.BROWSE_ID_HOME, ex.getMessage());
                clearVisitorData();
                return getAnonymousHomeFeed(hideShorts);
            }
            throw ex;
        }
    }

    @Override
    public MediaGroup getSubscriptionsFeed(boolean hideShorts) throws IOException {
        return fetchAuthenticatedEndpoint("Subscriptions", InnerTubeConfig.BROWSE_ID_SUBSCRIPTIONS, hideShorts);
    }

    @Override
    public MediaGroup getHistoryFeed() throws IOException {
        return fetchAuthenticatedEndpoint("History", InnerTubeConfig.BROWSE_ID_HISTORY, false);
    }

    @Override
    public MediaGroup getWatchLaterFeed(boolean hideShorts) throws IOException {
        return fetchAuthenticatedEndpoint("Watch Later", InnerTubeConfig.BROWSE_ID_WATCH_LATER, hideShorts);
    }

    @Override
    public MediaGroup getPlaylistsFeed(boolean hideShorts) throws IOException {
        return fetchAuthenticatedEndpoint("Playlists", InnerTubeConfig.BROWSE_ID_PLAYLISTS, hideShorts);
    }

    private MediaGroup fetchAuthenticatedEndpoint(String title, String browseId, boolean hideShorts) throws IOException {
        String token = currentAccessToken();
        if (Helpers.isNullOrBlank(token)) {
            throw new FeedException(
                    FeedErrorKind.AUTH,
                    403,
                    "Reauthorization required: YouTube access scope was not granted.",
                    "ACCESS_TOKEN_SCOPE_INSUFFICIENT"
            );
        }
        try {
            return fetchBrowseWithToken(title, browseId, null, hideShorts, token, true);
        } catch (FeedException ex) {
            if (ex.isInsufficientScope()) {
                notifyInsufficientScopes(browseId, ex.getMessage());
                throw ex;
            }
            if (ex.getHttpStatusCode() == 401) {
                String refreshed = tryRefreshToken();
                if (!Helpers.isNullOrBlank(refreshed)) {
                    try {
                        return fetchBrowseWithToken(title, browseId, null, hideShorts, refreshed, true);
                    } catch (FeedException retryEx) {
                        if (retryEx.isInsufficientScope()) {
                            notifyInsufficientScopes(browseId, retryEx.getMessage());
                        } else if (retryEx.getHttpStatusCode() == 401) {
                            notifyUnauthorized(browseId, retryEx.getMessage());
                        }
                        throw retryEx;
                    }
                }
                notifyUnauthorized(browseId, ex.getMessage());
            }
            throw ex;
        }
    }

    @Override
    public MediaGroup search(String query, boolean hideShorts) throws IOException {
        if (Helpers.isNullOrBlank(query)) {
            throw new FeedException(FeedErrorKind.UNKNOWN, "Search query cannot be blank");
        }
        ensureVisitorData();
        try {
            String requestJson = InnerTubeConfig.buildSearchRequest(query.trim(), mVisitorData).toString();
            ServiceHttpClient.Response response = executePostWithRetry(
                    InnerTubeConfig.SEARCH_URL,
                    requestJson,
                    "search",
                    null,
                    false
            );
            captureVisitorData(response);
            requireInnerTubeSuccess(response, "search");
            return parseMediaGroup("Search", response.body, hideShorts);
        } catch (JSONException ex) {
            throw new FeedException(FeedErrorKind.PARSE, 0, "Failed to build search request", ex);
        }
    }

    @Override
    public MediaGroup continueGroup(MediaGroup group, boolean hideShorts) throws IOException {
        if (group == null || !group.hasNextPage()) {
            return new MediaGroup(group != null ? group.getTitle() : "", new ArrayList<>(), null);
        }
        return continueGroup(group.getTitle(), group.getNextPageKey(), hideShorts);
    }

    @Override
    public MediaGroup continueGroup(String title, String nextPageKey, boolean hideShorts) throws IOException {
        if (Helpers.isNullOrBlank(nextPageKey)) {
            return new MediaGroup(title != null ? title : "", new ArrayList<>(), null);
        }
        String token = currentAccessToken();
        boolean authenticated = !Helpers.isNullOrBlank(token);
        if (!authenticated) {
            return fetchBrowseAnonymous(title != null ? title : "", null, nextPageKey, hideShorts);
        }
        try {
            return fetchBrowseWithToken(title != null ? title : "", null, nextPageKey, hideShorts, token, true);
        } catch (FeedException ex) {
            if (ex.isInsufficientScope()) {
                notifyInsufficientScopes("continuation", ex.getMessage());
            }
            throw ex;
        }
    }

    private void clearVisitorData() {
        mVisitorData = "";
        VisitorDataStore store = mVisitorDataStore;
        if (store != null) {
            store.clear();
        }
    }

    private void notifyInsufficientScopes(String endpoint, String reason) {
        AuthFailureListener listener = mAuthFailureListener;
        if (listener != null) {
            listener.onInsufficientScopes(endpoint, reason);
        }
    }

    private void notifyUnauthorized(String endpoint, String reason) {
        AuthFailureListener listener = mAuthFailureListener;
        if (listener != null) {
            listener.onUnauthorized(endpoint, reason);
        }
    }

    private String tryRefreshToken() {
        TokenRefreshHandler handler = mTokenRefreshHandler;
        if (handler == null) {
            return null;
        }
        String token = handler.refreshAccessToken();
        return Helpers.isNullOrBlank(token) ? null : token;
    }

    private void ensureVisitorData() {
        if (!Helpers.isNullOrBlank(mVisitorData)) {
            return;
        }
        try {
            String payload = InnerTubeConfig.buildVisitorIdRequest().toString();
            Map<String, String> headers = InnerTubeConfig.buildHeaders(null, null);
            ServiceHttpClient.Response response = mHttpClient.postJson(
                    InnerTubeConfig.VISITOR_ID_URL,
                    payload,
                    headers
            );
            if (response.isSuccessful()) {
                captureVisitorData(response);
            }
        } catch (Exception ex) {
            Log.d(TAG, "visitor_id bootstrap skipped: " + ex.getMessage());
        }
    }

    private void captureVisitorData(ServiceHttpClient.Response response) {
        if (response == null) {
            return;
        }
        String headerVisitor = response.getHeader("X-Goog-Visitor-Id");
        if (!Helpers.isNullOrBlank(headerVisitor)) {
            persistVisitorData(headerVisitor.trim());
            return;
        }
        if (!Helpers.isNullOrBlank(response.body) && response.body.contains("visitorData")) {
            try {
                JSONObject root = new JSONObject(response.body);
                JSONObject rc = root.optJSONObject("responseContext");
                if (rc != null) {
                    String vd = rc.optString("visitorData", "");
                    if (!vd.isEmpty()) {
                        persistVisitorData(vd);
                    }
                }
            } catch (JSONException ignored) {
                // Invalid JSON will be surfaced by the main parser.
            }
        }
    }

    private void persistVisitorData(String visitorData) {
        if (Helpers.isNullOrBlank(visitorData)) {
            return;
        }
        String trimmed = visitorData.trim();
        mVisitorData = trimmed;
        VisitorDataStore store = mVisitorDataStore;
        if (store != null && Helpers.isNullOrBlank(currentAccessToken())) {
            store.save(trimmed);
        }
    }

    private MediaGroup fetchBrowseAnonymous(
            String title,
            String browseId,
            String continuation,
            boolean hideShorts
    ) throws IOException {
        return fetchBrowseWithToken(title, browseId, continuation, hideShorts, null, false);
    }

    private MediaGroup fetchBrowseWithToken(
            String title,
            String browseId,
            String continuation,
            boolean hideShorts,
            String bearerToken,
            boolean useTvClient
    ) throws IOException {
        try {
            String requestJson = InnerTubeConfig.buildBrowseRequest(browseId, continuation, mVisitorData, useTvClient).toString();
            String label = browseId != null ? browseId : "continuation";
            ServiceHttpClient.Response response = executePostWithRetry(
                    InnerTubeConfig.BROWSE_URL,
                    requestJson,
                    label,
                    bearerToken,
                    useTvClient
            );
            captureVisitorData(response);
            requireInnerTubeSuccess(response, label);
            MediaGroup group = parseMediaGroup(title, response.body, hideShorts);
            Log.i(TAG, "browse=" + label
                    + " client=" + (useTvClient ? InnerTubeConfig.CLIENT_NAME_TVHTML5 : InnerTubeConfig.CLIENT_NAME_WEB)
                    + " http=" + response.code
                    + " items=" + group.getItems().size()
                    + " hasNext=" + group.hasNextPage()
                    + " auth=" + (!Helpers.isNullOrBlank(bearerToken)));
            return group;
        } catch (JSONException ex) {
            throw new FeedException(FeedErrorKind.PARSE, 0, "Failed to build browse request", ex);
        }
    }

    private ServiceHttpClient.Response executePostWithRetry(
            String url,
            String body,
            String label,
            String bearerToken,
            boolean useTvClient
    ) throws IOException {
        Map<String, String> headers = InnerTubeConfig.buildHeaders(mVisitorData, bearerToken, useTvClient);
        IOException lastError = null;
        for (int attempt = 0; attempt <= MAX_TRANSIENT_RETRIES; attempt++) {
            try {
                ServiceHttpClient.Response response = mHttpClient.postJson(url, body, headers);
                boolean transientHttp = response.code == 429 || (response.code >= 500 && response.code < 600);
                if (transientHttp && attempt < MAX_TRANSIENT_RETRIES) {
                    Log.w(TAG, "Retrying " + label + " after transient HTTP " + response.code);
                    sleepBackoff();
                    continue;
                }
                return response;
            } catch (FeedException ex) {
                lastError = ex;
                if (ex.getKind() == FeedErrorKind.NETWORK && attempt < MAX_TRANSIENT_RETRIES) {
                    Log.w(TAG, "Retrying " + label + " after network failure");
                    sleepBackoff();
                    continue;
                }
                throw ex;
            }
        }
        throw lastError != null ? lastError : new FeedException(FeedErrorKind.NETWORK, "Request failed");
    }

    private static void sleepBackoff() {
        try {
            Thread.sleep(RETRY_BACKOFF_MS);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        }
    }

    private static void requireInnerTubeSuccess(ServiceHttpClient.Response response, String label) throws IOException {
        if (!response.isSuccessful()) {
            FeedErrorKind kind = (response.code == 401 || response.code == 403)
                    ? FeedErrorKind.AUTH
                    : FeedErrorKind.HTTP;
            String detail = extractApiErrorMessage(response.body);
            String reason = extractApiErrorReason(response.body);
            String msg = detail.isEmpty()
                    ? "YouTube returned HTTP " + response.code + " (" + label + ")"
                    : "YouTube HTTP " + response.code + ": " + detail;
            Log.w(TAG, msg + (reason.isEmpty() ? "" : " [reason=" + reason + "]"));
            throw new FeedException(kind, response.code, msg, reason);
        }
    }

    private static String extractApiErrorMessage(String body) {
        if (Helpers.isNullOrBlank(body)) {
            return "";
        }
        try {
            JSONObject root = new JSONObject(body);
            JSONObject err = root.optJSONObject("error");
            if (err != null) {
                return err.optString("message", "");
            }
        } catch (JSONException ignored) {
            return "";
        }
        return "";
    }

    public static String extractApiErrorReason(String body) {
        if (Helpers.isNullOrBlank(body)) {
            return "";
        }
        try {
            JSONObject root = new JSONObject(body);
            JSONObject err = root.optJSONObject("error");
            if (err == null) {
                return "";
            }
            JSONArray details = err.optJSONArray("details");
            if (details != null) {
                for (int i = 0; i < details.length(); i++) {
                    JSONObject item = details.optJSONObject(i);
                    if (item != null) {
                        String reason = item.optString("reason", "");
                        if (!reason.isEmpty()) {
                            return reason;
                        }
                    }
                }
            }
            JSONArray errors = err.optJSONArray("errors");
            if (errors != null) {
                for (int i = 0; i < errors.length(); i++) {
                    JSONObject item = errors.optJSONObject(i);
                    if (item != null) {
                        String reason = item.optString("reason", "");
                        if (!reason.isEmpty()) {
                            return reason;
                        }
                    }
                }
            }
            return err.optString("status", "");
        } catch (JSONException ignored) {
            return "";
        }
    }

    private String currentAccessToken() {
        AuthTokenProvider provider = mAuthTokenProvider;
        if (provider == null) {
            return null;
        }
        String token = provider.getAccessToken();
        return Helpers.isNullOrBlank(token) ? null : token;
    }

    public static MediaGroup parseMediaGroup(String title, String json, boolean hideShorts) throws IOException {
        List<MediaItem> items = new ArrayList<>();
        Set<String> seenIds = new HashSet<>();
        if (Helpers.isNullOrBlank(json)) {
            return new MediaGroup(title, items, null);
        }
        try {
            JSONObject root = new JSONObject(json);
            JSONObject apiError = root.optJSONObject("error");
            if (apiError != null) {
                int code = apiError.optInt("code", 0);
                String msg = apiError.optString("message", "YouTube API error");
                String reason = extractApiErrorReason(json);
                FeedErrorKind kind = (code == 401 || code == 403) ? FeedErrorKind.AUTH : FeedErrorKind.HTTP;
                throw new FeedException(kind, code, msg, reason);
            }
            String nextPageKey = collectVideoRenderers(root, items, seenIds, hideShorts);
            return new MediaGroup(title, items, nextPageKey);
        } catch (JSONException ex) {
            throw new FeedException(FeedErrorKind.PARSE, 0, "Invalid InnerTube feed JSON", ex);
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

    private static String collectVideoRenderers(
            Object node,
            List<MediaItem> out,
            Set<String> seenIds,
            boolean hideShorts
    ) {
        String continuation = null;
        if (node instanceof JSONObject) {
            JSONObject obj = (JSONObject) node;

            // Modern YouTube Home / Subscriptions wrap items inside richItemRenderer.content
            JSONObject richItem = obj.optJSONObject("richItemRenderer");
            if (richItem != null && richItem.optJSONObject("content") != null) {
                return collectVideoRenderers(richItem.optJSONObject("content"), out, seenIds, hideShorts);
            }

            // Standard video renderers across WEB, MWEB, and TVHTML5 InnerTube responses
            String[] rendererKeys = {
                    "videoRenderer",
                    "gridVideoRenderer",
                    "compactVideoRenderer",
                    "videoWithContextRenderer",
                    "playlistVideoRenderer"
            };
            for (String key : rendererKeys) {
                JSONObject vr = obj.optJSONObject(key);
                if (vr != null) {
                    addItemIfValid(parseVideoRenderer(vr), out, seenIds, hideShorts);
                    return null;
                }
            }

            JSONObject tile = obj.optJSONObject("tileRenderer");
            if (tile != null) {
                addItemIfValid(parseTileRenderer(tile), out, seenIds, hideShorts);
                return null;
            }

            JSONObject contItem = obj.optJSONObject("continuationItemRenderer");
            if (contItem != null) {
                String token = extractContinuationToken(contItem);
                if (!Helpers.isNullOrBlank(token)) {
                    continuation = token;
                }
            }

            JSONArray names = obj.names();
            if (names != null) {
                for (int i = 0; i < names.length(); i++) {
                    String key = names.optString(i);
                    String found = collectVideoRenderers(obj.opt(key), out, seenIds, hideShorts);
                    if (continuation == null && !Helpers.isNullOrBlank(found)) {
                        continuation = found;
                    }
                }
            }
        } else if (node instanceof JSONArray) {
            JSONArray arr = (JSONArray) node;
            for (int i = 0; i < arr.length(); i++) {
                String found = collectVideoRenderers(arr.opt(i), out, seenIds, hideShorts);
                if (continuation == null && !Helpers.isNullOrBlank(found)) {
                    continuation = found;
                }
            }
        }
        return continuation;
    }

    private static void addItemIfValid(
            MediaItem item,
            List<MediaItem> out,
            Set<String> seenIds,
            boolean hideShorts
    ) {
        if (item == null || item.getVideoId().isEmpty()) {
            return;
        }
        if (hideShorts && item.isShort()) {
            return;
        }
        if (seenIds.add(item.getVideoId())) {
            out.add(item);
        }
    }

    private static String extractContinuationToken(JSONObject contItem) {
        JSONObject endpoint = contItem.optJSONObject("continuationEndpoint");
        if (endpoint == null) {
            return null;
        }
        JSONObject command = endpoint.optJSONObject("continuationCommand");
        if (command != null) {
            String token = command.optString("token", "");
            if (!token.isEmpty()) {
                return token;
            }
        }
        JSONObject exec = endpoint.optJSONObject("commandExecutorCommand");
        if (exec != null) {
            JSONArray commands = exec.optJSONArray("commands");
            if (commands != null) {
                for (int i = 0; i < commands.length(); i++) {
                    JSONObject c = commands.optJSONObject(i);
                    if (c != null && c.optJSONObject("continuationCommand") != null) {
                        String token = c.optJSONObject("continuationCommand").optString("token", "");
                        if (!token.isEmpty()) {
                            return token;
                        }
                    }
                }
            }
        }
        return null;
    }

    private static MediaItem parseVideoRenderer(JSONObject vr) {
        String videoId = vr.optString("videoId", "");
        if (videoId.isEmpty()) {
            return null;
        }
        String title = extractText(vr.optJSONObject("title"));
        String author = extractText(vr.optJSONObject("ownerText"));
        if (author.isEmpty()) {
            author = extractText(vr.optJSONObject("shortBylineText"));
        }
        if (author.isEmpty()) {
            author = extractText(vr.optJSONObject("longBylineText"));
        }
        String channelId = extractChannelId(vr.optJSONObject("ownerText"));
        if (channelId.isEmpty()) {
            channelId = extractChannelId(vr.optJSONObject("shortBylineText"));
        }
        String published = extractText(vr.optJSONObject("publishedTimeText"));
        String viewCountText = extractText(vr.optJSONObject("viewCountText"));
        if (viewCountText.isEmpty()) {
            viewCountText = extractText(vr.optJSONObject("shortViewCountText"));
        }
        long viewCount = parseViewCount(viewCountText);
        if (published.isEmpty() && !viewCountText.isEmpty()) {
            published = viewCountText;
        }

        String lengthText = extractText(vr.optJSONObject("lengthText"));
        if (lengthText.isEmpty()) {
            lengthText = extractOverlayDuration(vr.optJSONArray("thumbnailOverlays"));
        }
        boolean isLive = (lengthText.isEmpty() || "LIVE".equalsIgnoreCase(lengthText))
                && ((vr.optJSONArray("badges") != null && vr.optJSONArray("badges").toString().contains("LIVE"))
                || "LIVE".equalsIgnoreCase(lengthText));
        long durationMs = isLive ? 0L : parseLengthToMs(lengthText);
        String thumbUrl = extractBestThumbnail(vr.optJSONObject("thumbnail"));

        int type = isShortEndpoint(vr) ? MediaItem.TYPE_SHORT : MediaItem.TYPE_VIDEO;

        return new MediaItem(
                videoId,
                title,
                author,
                channelId,
                thumbUrl,
                durationMs,
                viewCount,
                published,
                type,
                isLive
        );
    }

    private static MediaItem parseTileRenderer(JSONObject tile) {
        String videoId = tile.optString("contentId", "");
        if (videoId.isEmpty()) {
            JSONObject onSelect = tile.optJSONObject("onSelectCommand");
            if (onSelect != null && onSelect.optJSONObject("watchEndpoint") != null) {
                videoId = onSelect.optJSONObject("watchEndpoint").optString("videoId", "");
            }
        }
        if (videoId.isEmpty()) {
            return null;
        }
        JSONObject metadata = tile.optJSONObject("metadata");
        JSONObject tileMeta = metadata != null ? metadata.optJSONObject("tileMetadataRenderer") : null;
        String title = tileMeta != null ? extractText(tileMeta.optJSONObject("title")) : "";
        String author = "";
        if (tileMeta != null) {
            JSONArray lines = tileMeta.optJSONArray("lines");
            if (lines != null && lines.length() > 0) {
                JSONObject line0 = lines.optJSONObject(0);
                if (line0 != null && line0.optJSONObject("lineRenderer") != null) {
                    JSONArray lineItems = line0.optJSONObject("lineRenderer").optJSONArray("items");
                    if (lineItems != null && lineItems.length() > 0) {
                        JSONObject li = lineItems.optJSONObject(0);
                        if (li != null && li.optJSONObject("lineItemRenderer") != null) {
                            author = extractText(li.optJSONObject("lineItemRenderer").optJSONObject("text"));
                        }
                    }
                }
            }
        }
        JSONObject header = tile.optJSONObject("header");
        JSONObject tileHeader = header != null ? header.optJSONObject("tileHeaderRenderer") : null;
        String thumbUrl = tileHeader != null ? extractBestThumbnail(tileHeader.optJSONObject("thumbnail")) : "";
        String lengthText = tileHeader != null ? extractOverlayDuration(tileHeader.optJSONArray("thumbnailOverlays")) : "";
        boolean isLive = "LIVE".equalsIgnoreCase(lengthText);
        long durationMs = isLive ? 0L : parseLengthToMs(lengthText);

        return new MediaItem(
                videoId,
                title,
                author,
                "",
                thumbUrl,
                durationMs,
                0L,
                "",
                MediaItem.TYPE_VIDEO,
                isLive
        );
    }

    private static boolean isShortEndpoint(JSONObject vr) {
        JSONObject nav = vr.optJSONObject("navigationEndpoint");
        if (nav == null) {
            return false;
        }
        if (nav.has("reelWatchEndpoint")) {
            return true;
        }
        JSONObject webMeta = nav.optJSONObject("commandMetadata");
        if (webMeta != null && webMeta.optJSONObject("webCommandMetadata") != null) {
            String url = webMeta.optJSONObject("webCommandMetadata").optString("url", "");
            return url.contains("/shorts/");
        }
        return false;
    }

    private static String extractChannelId(JSONObject textObj) {
        if (textObj == null) return "";
        JSONArray runs = textObj.optJSONArray("runs");
        if (runs == null || runs.length() == 0) return "";
        JSONObject run0 = runs.optJSONObject(0);
        if (run0 == null) return "";
        JSONObject nav = run0.optJSONObject("navigationEndpoint");
        if (nav != null && nav.optJSONObject("browseEndpoint") != null) {
            return nav.optJSONObject("browseEndpoint").optString("browseId", "");
        }
        return "";
    }

    private static String extractOverlayDuration(JSONArray overlays) {
        if (overlays == null) return "";
        for (int i = 0; i < overlays.length(); i++) {
            JSONObject overlay = overlays.optJSONObject(i);
            if (overlay == null) continue;
            JSONObject timeStatus = overlay.optJSONObject("thumbnailOverlayTimeStatusRenderer");
            if (timeStatus != null) {
                String text = extractText(timeStatus.optJSONObject("text"));
                if (!text.isEmpty()) return text;
                if ("LIVE".equalsIgnoreCase(timeStatus.optString("style", ""))) {
                    return "LIVE";
                }
            }
        }
        return "";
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
        String url = last != null ? last.optString("url", "") : "";
        if (url.startsWith("//")) {
            return "https:" + url;
        }
        return url;
    }

    private static long parseViewCount(String text) {
        if (Helpers.isNullOrBlank(text)) {
            return 0L;
        }
        String lower = text.toLowerCase(Locale.US).replace(",", "").trim();
        StringBuilder numBuf = new StringBuilder();
        double multiplier = 1.0;
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            if ((c >= '0' && c <= '9') || c == '.') {
                numBuf.append(c);
            } else if (numBuf.length() > 0) {
                if (c == 'k') multiplier = 1_000.0;
                else if (c == 'm') multiplier = 1_000_000.0;
                else if (c == 'b') multiplier = 1_000_000_000.0;
                break;
            }
        }
        if (numBuf.length() == 0) {
            return 0L;
        }
        try {
            return Math.round(Double.parseDouble(numBuf.toString()) * multiplier);
        } catch (NumberFormatException ignored) {
            return 0L;
        }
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
