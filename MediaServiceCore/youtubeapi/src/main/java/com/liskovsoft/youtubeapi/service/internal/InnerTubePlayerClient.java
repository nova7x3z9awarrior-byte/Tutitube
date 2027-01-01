package com.liskovsoft.youtubeapi.service.internal;

import org.json.JSONException;
import org.json.JSONObject;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Supported InnerTube /player client profiles used in a controlled fallback chain.
 * Prioritizes clients that commonly return direct, unencrypted HTTPS streams without requiring a JS runtime.
 */
public final class InnerTubePlayerClient {
    public final String clientName;
    public final String clientIdHeader;
    public final String clientVersion;
    public final String userAgent;
    public final String osName;
    public final String osVersion;
    public final String deviceMake;
    public final String deviceModel;
    public final boolean supportsAuth;
    public final boolean isEmbedded;

    public InnerTubePlayerClient(
            String clientName,
            String clientIdHeader,
            String clientVersion,
            String userAgent,
            String osName,
            String osVersion,
            String deviceMake,
            String deviceModel,
            boolean supportsAuth,
            boolean isEmbedded
    ) {
        this.clientName = clientName;
        this.clientIdHeader = clientIdHeader;
        this.clientVersion = clientVersion;
        this.userAgent = userAgent;
        this.osName = osName;
        this.osVersion = osVersion;
        this.deviceMake = deviceMake;
        this.deviceModel = deviceModel;
        this.supportsAuth = supportsAuth;
        this.isEmbedded = isEmbedded;
    }

    public static final InnerTubePlayerClient ANDROID_VR = new InnerTubePlayerClient(
            "ANDROID_VR",
            "28",
            "1.61.48",
            "com.google.android.apps.youtube.vr.oculus/1.61.48 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
            "Android",
            "12L",
            "Oculus",
            "Quest 3",
            false,
            false
    );

    public static final InnerTubePlayerClient IOS = new InnerTubePlayerClient(
            "IOS",
            "5",
            "20.03.02",
            "com.google.ios.youtube/20.03.02 (iPhone16,2; U; CPU iOS 18_2 like Mac OS X;)",
            "iPhone",
            "18.2.0.22C152",
            "Apple",
            "iPhone16,2",
            false,
            false
    );

    public static final InnerTubePlayerClient TV_EMBEDDED = new InnerTubePlayerClient(
            "TVHTML5_SIMPLY_EMBEDDED_PLAYER",
            "85",
            "2.0",
            "Mozilla/5.0 (SMART-TV; LINUX; Tizen 6.0) AppleWebKit/537.36 (KHTML, like Gecko) Version/6.0 TV Safari/537.36",
            null,
            null,
            null,
            null,
            true,
            true
    );

    public static final InnerTubePlayerClient ANDROID = new InnerTubePlayerClient(
            "ANDROID",
            "3",
            "20.10.38",
            "com.google.android.youtube/20.10.38 (Linux; U; Android 14) gzip",
            "Android",
            "14",
            null,
            null,
            true,
            false
    );

    public static final InnerTubePlayerClient WEB = new InnerTubePlayerClient(
            InnerTubeConfig.CLIENT_NAME_WEB,
            InnerTubeConfig.CLIENT_NAME_ID_WEB,
            InnerTubeConfig.CLIENT_VERSION_WEB,
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36",
            null,
            null,
            null,
            null,
            true,
            false
    );

    public static final List<InnerTubePlayerClient> FALLBACK_CHAIN = Arrays.asList(
            ANDROID_VR,
            IOS,
            TV_EMBEDDED,
            ANDROID,
            WEB
    );

    public JSONObject buildRequestBody(String videoId, String visitorData) throws JSONException {
        JSONObject client = new JSONObject();
        client.put("clientName", clientName);
        client.put("clientVersion", clientVersion);
        client.put("hl", "en");
        client.put("gl", "US");
        if (osName != null) client.put("osName", osName);
        if (osVersion != null) client.put("osVersion", osVersion);
        if (deviceMake != null) client.put("deviceMake", deviceMake);
        if (deviceModel != null) client.put("deviceModel", deviceModel);
        if (visitorData != null && !visitorData.isEmpty()) {
            client.put("visitorData", visitorData);
        }

        JSONObject context = new JSONObject();
        context.put("client", client);
        if (isEmbedded) {
            JSONObject thirdParty = new JSONObject();
            thirdParty.put("embedUrl", InnerTubeConfig.INNERTUBE_ORIGIN + "/");
            context.put("thirdParty", thirdParty);
        }

        JSONObject body = new JSONObject();
        body.put("context", context);
        body.put("videoId", videoId);
        body.put("contentCheckOk", true);
        body.put("racyCheckOk", true);
        return body;
    }

    public Map<String, String> buildHeaders(String visitorData, String bearerToken) {
        Map<String, String> headers = new HashMap<>();
        headers.put("Origin", InnerTubeConfig.INNERTUBE_ORIGIN);
        headers.put("Referer", InnerTubeConfig.INNERTUBE_ORIGIN + "/");
        headers.put("User-Agent", userAgent);
        headers.put("X-YouTube-Client-Name", clientIdHeader);
        headers.put("X-YouTube-Client-Version", clientVersion);
        if (visitorData != null && !visitorData.isEmpty()) {
            headers.put("X-Goog-Visitor-Id", visitorData);
        }
        if (supportsAuth && bearerToken != null && !bearerToken.isEmpty()) {
            headers.put("Authorization", "Bearer " + bearerToken);
        }
        return headers;
    }
}
