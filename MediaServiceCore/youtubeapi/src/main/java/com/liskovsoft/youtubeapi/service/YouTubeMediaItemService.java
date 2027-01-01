package com.liskovsoft.youtubeapi.service;

import com.liskovsoft.mediaserviceinterfaces.MediaItemService;
import com.liskovsoft.mediaserviceinterfaces.data.MediaFormatStream;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo;
import com.liskovsoft.mediaserviceinterfaces.data.PlayabilityStatus;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.youtubeapi.common.helpers.ServiceHttpClient;
import com.liskovsoft.youtubeapi.service.internal.InnerTubeConfig;
import com.liskovsoft.youtubeapi.service.internal.InnerTubePlayerClient;
import com.liskovsoft.youtubeapi.service.internal.SignatureCipherParser;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Multi-client InnerTube /player resolver inspecting streamingData.formats, adaptiveFormats,
 * signatureCipher, cipher, n-parameters, and playabilityStatus restrictions.
 * Never passes unresolved cipher URLs to ExoPlayer and never logs auth tokens or stream URLs.
 */
public final class YouTubeMediaItemService implements MediaItemService {
    private static final String TAG = "YouTubeMediaItemService";

    private final ServiceHttpClient mHttpClient;
    private final List<InnerTubePlayerClient> mClients;
    private volatile AuthTokenProvider mAuthTokenProvider;
    private volatile VisitorDataProvider mVisitorDataProvider;
    private volatile SignatureCipherParser.SignatureDecipherer mDecipherer;

    public YouTubeMediaItemService(ServiceHttpClient httpClient) {
        this(httpClient, InnerTubePlayerClient.FALLBACK_CHAIN);
    }

    public YouTubeMediaItemService(ServiceHttpClient httpClient, List<InnerTubePlayerClient> clients) {
        mHttpClient = httpClient;
        mClients = clients != null && !clients.isEmpty() ? clients : InnerTubePlayerClient.FALLBACK_CHAIN;
    }

    @Override
    public void setAuthTokenProvider(AuthTokenProvider provider) {
        mAuthTokenProvider = provider;
    }

    @Override
    public void setVisitorDataProvider(VisitorDataProvider provider) {
        mVisitorDataProvider = provider;
    }

    public void setSignatureDecipherer(SignatureCipherParser.SignatureDecipherer decipherer) {
        mDecipherer = decipherer;
    }

    @Override
    public MediaItemFormatInfo getFormatInfo(String videoId) throws IOException {
        String cleanId = Helpers.sanitizeVideoId(videoId);
        if (cleanId == null) {
            throw new IOException("Invalid YouTube video ID");
        }
        String visitorData = mVisitorDataProvider != null ? mVisitorDataProvider.getVisitorData() : null;
        String token = mAuthTokenProvider != null ? mAuthTokenProvider.getAccessToken() : null;

        MediaItemFormatInfo bestFallback = null;
        IOException lastError = null;

        for (InnerTubePlayerClient client : mClients) {
            try {
                String requestJson = client.buildRequestBody(cleanId, visitorData).toString();
                ServiceHttpClient.Response response = mHttpClient.postJson(
                        InnerTubeConfig.PLAYER_URL,
                        requestJson,
                        client.buildHeaders(visitorData, token)
                );
                if (!response.isSuccessful()) {
                    Log.w(TAG, "player video=" + cleanId + " client=" + client.clientName + " http=" + response.code);
                    lastError = new IOException("InnerTube player HTTP " + response.code + " (" + client.clientName + ")");
                    continue;
                }

                MediaItemFormatInfo info = parseFormatInfo(cleanId, response.body, client.clientName, mDecipherer);
                PlayabilityStatus status = info.getPlayabilityStatus();
                Log.i(TAG, "player video=" + cleanId
                        + " client=" + client.clientName
                        + " status=" + status.getKind()
                        + " playableDirect=" + info.hasPlayableDirectStream()
                        + " ciphered=" + info.getCipheredFormatCount()
                        + " hasHls=" + MediaItemFormatInfo.isValidHttps(info.getHlsManifestUrl())
                        + " hasDash=" + MediaItemFormatInfo.isValidHttps(info.getDashManifestUrl()));

                // Stop immediately once we have a valid, non-ciphered playable stream!
                if (status.isPlayable() && info.hasPlayableDirectStream()) {
                    return info;
                }

                // Track the most informative fallback response (prefer ciphered/restricted over empty errors).
                if (bestFallback == null
                        || (info.getCipheredFormatCount() > bestFallback.getCipheredFormatCount())
                        || (bestFallback.getPlayabilityStatus().getKind() == PlayabilityStatus.Kind.OK
                        && status.getKind() != PlayabilityStatus.Kind.OK)) {
                    bestFallback = info;
                }

                // Do not keep spamming fallback clients when YouTube returns a hard terminal restriction.
                if (status.getKind() == PlayabilityStatus.Kind.UNAVAILABLE
                        || status.getKind() == PlayabilityStatus.Kind.REGION_RESTRICTED
                        || status.getKind() == PlayabilityStatus.Kind.LIVE_STREAM_OFFLINE) {
                    return info;
                }
            } catch (JSONException ex) {
                lastError = new IOException("Failed to build player request (" + client.clientName + ")", ex);
            } catch (IOException ex) {
                lastError = ex;
                Log.w(TAG, "player video=" + cleanId + " client=" + client.clientName + " error=" + ex.getMessage());
            }
        }

        if (bestFallback != null) {
            return bestFallback;
        }
        throw lastError != null ? lastError : new IOException("Unable to resolve playback streams");
    }

    public static MediaItemFormatInfo parseFormatInfo(String videoId, String json) throws IOException {
        return parseFormatInfo(videoId, json, "", null);
    }

    public static MediaItemFormatInfo parseFormatInfo(
            String videoId,
            String json,
            String clientUsed,
            SignatureCipherParser.SignatureDecipherer decipherer
    ) throws IOException {
        try {
            JSONObject root = new JSONObject(json);
            PlayabilityStatus playability = parsePlayabilityStatus(root.optJSONObject("playabilityStatus"));

            JSONObject details = root.optJSONObject("videoDetails");
            String title = details != null ? details.optString("title", "") : "";
            String author = details != null ? details.optString("author", "") : "";
            String description = details != null ? details.optString("shortDescription", "") : "";
            long lengthSeconds = details != null ? details.optLong("lengthSeconds", 0L) : 0L;
            boolean isLive = details != null && details.optBoolean("isLiveContent", false);

            JSONObject streaming = root.optJSONObject("streamingData");
            String hlsUrl = streaming != null ? nullIfBlank(streaming.optString("hlsManifestUrl", "")) : null;
            String dashUrl = streaming != null ? nullIfBlank(streaming.optString("dashManifestUrl", "")) : null;

            List<MediaFormatStream> formats = new ArrayList<>();
            List<String> directUrls = new ArrayList<>();

            if (streaming != null) {
                parseFormatArray(streaming.optJSONArray("formats"), true, decipherer, formats, directUrls);
                parseFormatArray(streaming.optJSONArray("adaptiveFormats"), false, decipherer, formats, directUrls);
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
                    directUrls,
                    formats,
                    playability,
                    clientUsed
            );
        } catch (JSONException ex) {
            throw new IOException("Invalid InnerTube player JSON", ex);
        }
    }

    private static void parseFormatArray(
            JSONArray array,
            boolean isMuxedArray,
            SignatureCipherParser.SignatureDecipherer decipherer,
            List<MediaFormatStream> outFormats,
            List<String> outDirectUrls
    ) {
        if (array == null) return;
        for (int i = 0; i < array.length(); i++) {
            JSONObject fmt = array.optJSONObject(i);
            if (fmt == null) continue;

            int itag = fmt.optInt("itag", 0);
            String mimeType = fmt.optString("mimeType", "");
            int width = fmt.optInt("width", 0);
            int height = fmt.optInt("height", 0);
            long bitrate = fmt.optLong("bitrate", 0L);

            boolean isAudioOnly = mimeType.toLowerCase(Locale.US).startsWith("audio/");
            boolean isMuxed = isMuxedArray && !isAudioOnly && (mimeType.isEmpty() || mimeType.toLowerCase(Locale.US).startsWith("video/"));

            String plainUrl = fmt.optString("url", "");
            String sigCipher = fmt.optString("signatureCipher", "");
            String legacyCipher = fmt.optString("cipher", "");

            if (!Helpers.isNullOrBlank(plainUrl) && plainUrl.startsWith("https://")) {
                boolean hasN = SignatureCipherParser.hasNParam(plainUrl);
                outFormats.add(new MediaFormatStream(
                        itag, plainUrl, mimeType, width, height, bitrate,
                        isMuxed, isAudioOnly, false, "", hasN
                ));
                outDirectUrls.add(plainUrl);
            } else {
                String rawCipher = !Helpers.isNullOrBlank(sigCipher) ? sigCipher : legacyCipher;
                if (!Helpers.isNullOrBlank(rawCipher)) {
                    String cipherType = !Helpers.isNullOrBlank(sigCipher) ? "signatureCipher" : "cipher";
                    SignatureCipherParser.CipherComponents components = SignatureCipherParser.parseCipher(rawCipher);
                    String resolved = SignatureCipherParser.tryResolveCipherUrl(components, decipherer);
                    boolean hasN = components != null && components.hasNParam;
                    if (!Helpers.isNullOrBlank(resolved) && resolved.startsWith("https://")) {
                        outFormats.add(new MediaFormatStream(
                                itag, resolved, mimeType, width, height, bitrate,
                                isMuxed, isAudioOnly, false, cipherType, hasN
                        ));
                        outDirectUrls.add(resolved);
                    } else {
                        // Never place an unresolved cipher URL into directUrl or outDirectUrls!
                        outFormats.add(new MediaFormatStream(
                                itag, "", mimeType, width, height, bitrate,
                                isMuxed, isAudioOnly, true, cipherType, hasN
                        ));
                    }
                }
            }
        }
    }

    public static PlayabilityStatus parsePlayabilityStatus(JSONObject statusObj) {
        if (statusObj == null) {
            return PlayabilityStatus.ok();
        }
        String raw = statusObj.optString("status", "OK");
        String reason = statusObj.optString("reason", "");
        if (reason.isEmpty()) {
            JSONObject errorScreen = statusObj.optJSONObject("errorScreen");
            if (errorScreen != null) {
                JSONObject renderer = errorScreen.optJSONObject("playerErrorMessageRenderer");
                if (renderer != null) {
                    JSONObject reasonObj = renderer.optJSONObject("reason");
                    if (reasonObj != null) {
                        reason = reasonObj.optString("simpleText", "");
                    }
                }
            }
        }

        String lowerRaw = raw.toUpperCase(Locale.US);
        String lowerReason = reason.toLowerCase(Locale.US);
        if ("OK".equals(lowerRaw)) {
            return PlayabilityStatus.ok();
        }
        if ("LOGIN_REQUIRED".equals(lowerRaw)) {
            if (lowerReason.contains("age") || lowerReason.contains("confirm your age")) {
                return new PlayabilityStatus(PlayabilityStatus.Kind.AGE_RESTRICTED, raw, reason);
            }
            if (lowerReason.contains("bot") || lowerReason.contains("sign in to confirm")) {
                return new PlayabilityStatus(PlayabilityStatus.Kind.TEMPORARILY_BLOCKED, raw, reason);
            }
            return new PlayabilityStatus(PlayabilityStatus.Kind.LOGIN_REQUIRED, raw, reason);
        }
        if ("LIVE_STREAM_OFFLINE".equals(lowerRaw)) {
            return new PlayabilityStatus(PlayabilityStatus.Kind.LIVE_STREAM_OFFLINE, raw, reason);
        }
        if (lowerReason.contains("country") || lowerReason.contains("region") || lowerReason.contains("not made this video available in your")) {
            return new PlayabilityStatus(PlayabilityStatus.Kind.REGION_RESTRICTED, raw, reason);
        }
        if (lowerReason.contains("age")) {
            return new PlayabilityStatus(PlayabilityStatus.Kind.AGE_RESTRICTED, raw, reason);
        }
        if ("UNPLAYABLE".equals(lowerRaw) || "ERROR".equals(lowerRaw)) {
            if (lowerReason.contains("unavailable") || lowerReason.contains("removed") || lowerReason.contains("private") || lowerReason.contains("deleted")) {
                return new PlayabilityStatus(PlayabilityStatus.Kind.UNAVAILABLE, raw, reason);
            }
            if (lowerReason.contains("try again") || lowerReason.contains("blocked")) {
                return new PlayabilityStatus(PlayabilityStatus.Kind.TEMPORARILY_BLOCKED, raw, reason);
            }
            return new PlayabilityStatus(PlayabilityStatus.Kind.UNAVAILABLE, raw, reason);
        }
        return new PlayabilityStatus(PlayabilityStatus.Kind.ERROR, raw, reason);
    }

    private static String nullIfBlank(String value) {
        return Helpers.isNullOrBlank(value) ? null : value.trim();
    }
}
