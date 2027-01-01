package com.liskovsoft.googlecommon.common.constants;

import com.liskovsoft.mediaserviceinterfaces.data.AppOAuthConfig;
import com.liskovsoft.mediaserviceinterfaces.data.FeedErrorKind;
import com.liskovsoft.mediaserviceinterfaces.data.FeedException;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.youtubeapi.common.helpers.ServiceHttpClient;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Retrieves supported upstream OAuth configuration JSON dynamically at runtime
 * mirroring SmartTube/NewTube's ConstantsService without hardcoding credentials.
 * Never logs client IDs, secrets, or raw configuration JSON payloads.
 */
public final class ConstantsService {
    public static final String CONSTANTS_URL =
            "https://github.com/yuliskov/SmartTube/releases/download/latest/constants.json";

    private static final String TAG = "ConstantsService";
    private static final long CACHE_TTL_MS = 60L * 60L * 1_000L; // 1 hour

    private final ServiceHttpClient mHttpClient;
    private final String mConfigUrl;
    private final AtomicReference<AppOAuthConfig> mCachedConfig = new AtomicReference<>();
    private final AtomicLong mCachedAtMs = new AtomicLong(0L);

    public ConstantsService(ServiceHttpClient httpClient) {
        this(httpClient, CONSTANTS_URL);
    }

    public ConstantsService(ServiceHttpClient httpClient, String configUrl) {
        mHttpClient = httpClient;
        mConfigUrl = configUrl != null ? configUrl : CONSTANTS_URL;
    }

    public AppOAuthConfig resolveOAuthConfig(String buildTimeClientId, String buildTimeClientSecret)
            throws IOException {
        if (!Helpers.isNullOrBlank(buildTimeClientId)) {
            return new AppOAuthConfig(buildTimeClientId, buildTimeClientSecret, "build_config");
        }
        return fetchRemoteOAuthConfig(false);
    }

    public AppOAuthConfig fetchRemoteOAuthConfig(boolean forceRefresh) throws IOException {
        AppOAuthConfig cached = mCachedConfig.get();
        long ageMs = System.currentTimeMillis() - mCachedAtMs.get();
        if (!forceRefresh && cached != null && cached.isUsable() && ageMs >= 0L && ageMs < CACHE_TTL_MS) {
            return cached;
        }
        if (!mConfigUrl.startsWith("https://")) {
            throw new FeedException(FeedErrorKind.CONFIG, 0, "Configuration endpoint must use HTTPS");
        }

        ServiceHttpClient.Response response;
        try {
            response = mHttpClient.get(mConfigUrl);
        } catch (FeedException ex) {
            Log.w(TAG, "Failed to reach upstream config endpoint: " + ex.getKind());
            throw new FeedException(FeedErrorKind.CONFIG, ex.getHttpStatusCode(),
                    "Unable to fetch OAuth configuration: " + ex.getMessage(), ex);
        }

        if (!response.isSuccessful()) {
            Log.w(TAG, "Upstream config endpoint returned HTTP " + response.code);
            throw new FeedException(
                    FeedErrorKind.CONFIG,
                    response.code,
                    "Upstream OAuth configuration unavailable (HTTP " + response.code + ")"
            );
        }

        AppOAuthConfig parsed = parseOAuthConfig(response.body);
        if (!parsed.isUsable()) {
            throw new FeedException(
                    FeedErrorKind.CONFIG,
                    0,
                    "Upstream configuration did not include a usable OAuth client ID"
            );
        }

        mCachedConfig.set(parsed);
        mCachedAtMs.set(System.currentTimeMillis());
        Log.i(TAG, "Loaded upstream OAuth configuration successfully");
        return parsed;
    }

    public void clearCache() {
        mCachedConfig.set(null);
        mCachedAtMs.set(0L);
    }

    public static AppOAuthConfig parseOAuthConfig(String json) throws IOException {
        if (Helpers.isNullOrBlank(json)) {
            throw new FeedException(FeedErrorKind.CONFIG, 0, "Upstream configuration response was empty");
        }
        try {
            JSONObject root = new JSONObject(json);
            String clientId = findFirstNonBlank(root,
                    "clientId", "client_id", "oauthClientId", "oauth_client_id", "tvClientId", "tv_client_id");
            String clientSecret = findFirstNonBlank(root,
                    "clientSecret", "client_secret", "oauthClientSecret", "oauth_client_secret", "tvClientSecret", "tv_client_secret");

            if (clientId.isEmpty()) {
                for (String nestedKey : new String[]{"oauth", "google", "auth", "tv"}) {
                    JSONObject nested = root.optJSONObject(nestedKey);
                    if (nested != null) {
                        clientId = findFirstNonBlank(nested,
                                "clientId", "client_id", "oauthClientId", "oauth_client_id", "tvClientId", "tv_client_id");
                        if (clientSecret.isEmpty()) {
                            clientSecret = findFirstNonBlank(nested,
                                    "clientSecret", "client_secret", "oauthClientSecret", "oauth_client_secret");
                        }
                        if (!clientId.isEmpty()) {
                            break;
                        }
                    }
                }
            }

            return new AppOAuthConfig(clientId, clientSecret, "upstream_constants");
        } catch (JSONException ex) {
            throw new FeedException(FeedErrorKind.CONFIG, 0, "Upstream configuration JSON is invalid", ex);
        }
    }

    private static String findFirstNonBlank(JSONObject obj, String... keys) {
        for (String key : keys) {
            String value = obj.optString(key, "").trim();
            if (!value.isEmpty()) {
                return value;
            }
        }
        return "";
    }
}
