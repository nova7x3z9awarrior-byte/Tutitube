package com.liskovsoft.youtubeapi.service;

import com.liskovsoft.mediaserviceinterfaces.SignInService;
import com.liskovsoft.mediaserviceinterfaces.data.AccountInfo;
import com.liskovsoft.mediaserviceinterfaces.data.AuthPollResult;
import com.liskovsoft.mediaserviceinterfaces.data.AuthSession;
import com.liskovsoft.mediaserviceinterfaces.data.DeviceCodeResponse;
import com.liskovsoft.mediaserviceinterfaces.data.FeedErrorKind;
import com.liskovsoft.mediaserviceinterfaces.data.FeedException;
import com.liskovsoft.mediaserviceinterfaces.data.TokenResponse;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.youtubeapi.common.helpers.ServiceHttpClient;
import com.liskovsoft.youtubeapi.service.internal.InnerTubeConfig;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.net.URLEncoder;
import java.util.Collections;
import java.util.Map;

/**
 * OAuth 2.0 Device Authorization Grant service (RFC 8628 / Google OAuth 2.0).
 * Does not hardcode client IDs, client secrets, or mock tokens.
 * Never logs tokens or client secrets.
 */
public final class YouTubeSignInService implements SignInService {
    private static final String GRANT_TYPE_DEVICE = "urn:ietf:params:oauth:grant-type:device_code";
    private static final String GRANT_TYPE_REFRESH = "refresh_token";

    private final ServiceHttpClient mHttpClient;
    private volatile AuthSession mCurrentSession;
    private volatile SessionListener mSessionListener;

    public YouTubeSignInService(ServiceHttpClient httpClient) {
        mHttpClient = httpClient;
    }

    @Override
    public boolean isSignedIn() {
        AuthSession session = mCurrentSession;
        return session != null
                && !session.isReauthRequired()
                && !session.getAccessToken().isEmpty()
                && !session.isScopeExplicitlyInsufficient();
    }

    @Override
    public AccountInfo getSelectedAccount() {
        AuthSession session = mCurrentSession;
        return session != null ? session.getAccountInfo() : null;
    }

    @Override
    public AuthSession getCurrentSession() {
        return mCurrentSession;
    }

    @Override
    public String getAccessToken() {
        AuthSession session = mCurrentSession;
        if (session == null
                || session.isReauthRequired()
                || session.getAccessToken().isEmpty()
                || session.isScopeExplicitlyInsufficient()) {
            return null;
        }
        return session.getAccessToken();
    }

    @Override
    public String getGrantedScope() {
        AuthSession session = mCurrentSession;
        return session != null ? session.getGrantedScope() : "";
    }

    @Override
    public boolean hasRequiredYouTubeScope() {
        AuthSession session = mCurrentSession;
        return session != null
                && !session.isReauthRequired()
                && !session.isScopeExplicitlyInsufficient();
    }

    @Override
    public boolean isReauthRequired() {
        AuthSession session = mCurrentSession;
        return session != null && (session.isReauthRequired() || session.isScopeExplicitlyInsufficient());
    }

    @Override
    public void markReauthorizationRequired(String rejectedScope) {
        AuthSession session = mCurrentSession;
        if (session == null) {
            return;
        }
        AuthSession updated = session.asReauthRequired(rejectedScope);
        mCurrentSession = updated;
        notifyListener(updated);
    }

    @Override
    public void setSession(AuthSession session) {
        mCurrentSession = session;
        notifyListener(session);
    }

    @Override
    public void setSessionListener(SessionListener listener) {
        mSessionListener = listener;
    }

    @Override
    public DeviceCodeResponse requestDeviceCode(String clientId) throws IOException {
        if (Helpers.isNullOrBlank(clientId)) {
            throw new FeedException(FeedErrorKind.AUTH, 0, "OAuth client ID is not configured");
        }
        String form = "client_id=" + URLEncoder.encode(clientId.trim(), "UTF-8")
                + "&scope=" + URLEncoder.encode(InnerTubeConfig.OAUTH_SCOPES, "UTF-8");
        ServiceHttpClient.Response response = mHttpClient.postForm(InnerTubeConfig.OAUTH_DEVICE_CODE_URL, form);
        if (!response.isSuccessful()) {
            String desc = extractOAuthErrorDescription(response.body);
            throw new FeedException(
                    FeedErrorKind.AUTH,
                    response.code,
                    desc.isEmpty() ? "OAuth device-code HTTP " + response.code : desc
            );
        }
        return parseDeviceCode(response.body);
    }

    @Override
    public AuthPollResult pollForToken(String clientId, String clientSecret, String deviceCode) throws IOException {
        if (Helpers.isNullOrBlank(clientId) || Helpers.isNullOrBlank(deviceCode)) {
            return AuthPollResult.error("invalid_request", "Missing OAuth client ID or device code");
        }
        StringBuilder form = new StringBuilder();
        form.append("client_id=").append(URLEncoder.encode(clientId.trim(), "UTF-8"));
        if (!Helpers.isNullOrBlank(clientSecret)) {
            form.append("&client_secret=").append(URLEncoder.encode(clientSecret.trim(), "UTF-8"));
        }
        form.append("&device_code=").append(URLEncoder.encode(deviceCode.trim(), "UTF-8"));
        form.append("&grant_type=").append(URLEncoder.encode(GRANT_TYPE_DEVICE, "UTF-8"));

        ServiceHttpClient.Response response = mHttpClient.postForm(InnerTubeConfig.OAUTH_TOKEN_URL, form.toString());
        return parsePollResult(response.code, response.body);
    }

    @Override
    public TokenResponse refreshAccessToken(String clientId, String clientSecret, String refreshToken) throws IOException {
        return refreshAccessToken(clientId, clientSecret, refreshToken, "");
    }

    @Override
    public TokenResponse refreshAccessToken(
            String clientId,
            String clientSecret,
            String refreshToken,
            String previousScope
    ) throws IOException {
        if (Helpers.isNullOrBlank(clientId) || Helpers.isNullOrBlank(refreshToken)) {
            throw new FeedException(FeedErrorKind.AUTH, 0, "Cannot refresh token without client ID and refresh token");
        }
        StringBuilder form = new StringBuilder();
        form.append("client_id=").append(URLEncoder.encode(clientId.trim(), "UTF-8"));
        if (!Helpers.isNullOrBlank(clientSecret)) {
            form.append("&client_secret=").append(URLEncoder.encode(clientSecret.trim(), "UTF-8"));
        }
        form.append("&refresh_token=").append(URLEncoder.encode(refreshToken.trim(), "UTF-8"));
        form.append("&grant_type=").append(URLEncoder.encode(GRANT_TYPE_REFRESH, "UTF-8"));

        ServiceHttpClient.Response response = mHttpClient.postForm(InnerTubeConfig.OAUTH_TOKEN_URL, form.toString());
        if (!response.isSuccessful()) {
            String desc = extractOAuthErrorDescription(response.body);
            throw new FeedException(
                    FeedErrorKind.AUTH,
                    response.code,
                    desc.isEmpty() ? "Token refresh HTTP " + response.code : desc
            );
        }
        TokenResponse refreshed = parseTokenResponse(response.body);
        String effectiveRefresh = refreshed.getRefreshToken().isEmpty() ? refreshToken : refreshed.getRefreshToken();
        // Per RFC 6749 §5.1, omitted scope on refresh retains previousScope; an explicit scope supersedes it.
        String effectiveScope = refreshed.getScope().isEmpty()
                ? (previousScope != null ? previousScope.trim() : "")
                : refreshed.getScope();
        return new TokenResponse(
                refreshed.getAccessToken(),
                effectiveRefresh,
                refreshed.getExpiresInSeconds(),
                refreshed.getTokenType(),
                effectiveScope
        );
    }

    @Override
    public AccountInfo fetchAccountInfo(String accessToken) throws IOException {
        if (Helpers.isNullOrBlank(accessToken)) {
            throw new FeedException(FeedErrorKind.AUTH, 0, "Access token is missing");
        }
        Map<String, String> headers = Collections.singletonMap("Authorization", "Bearer " + accessToken.trim());
        ServiceHttpClient.Response response = mHttpClient.get(InnerTubeConfig.OAUTH_USERINFO_URL, headers);
        if (!response.isSuccessful()) {
            throw new FeedException(FeedErrorKind.AUTH, response.code, "Unable to fetch Google account info (HTTP " + response.code + ")");
        }
        return parseAccountInfo(response.body);
    }

    @Override
    public void signOut() {
        mCurrentSession = null;
        notifyListener(null);
    }

    private void notifyListener(AuthSession session) {
        SessionListener listener = mSessionListener;
        if (listener != null) {
            listener.onSessionChanged(session);
        }
    }

    public static DeviceCodeResponse parseDeviceCode(String json) throws IOException {
        try {
            JSONObject obj = new JSONObject(json);
            String verificationUrl = obj.optString("verification_url", "");
            if (verificationUrl.isEmpty()) {
                verificationUrl = obj.optString("verification_uri", "");
            }
            return new DeviceCodeResponse(
                    obj.optString("device_code", ""),
                    obj.optString("user_code", ""),
                    verificationUrl,
                    obj.optInt("expires_in", 0),
                    obj.optInt("interval", 5)
            );
        } catch (JSONException ex) {
            throw new FeedException(FeedErrorKind.PARSE, 0, "Invalid device-code JSON", ex);
        }
    }

    public static AuthPollResult parsePollResult(int httpStatus, String json) throws IOException {
        if (httpStatus >= 200 && httpStatus < 300) {
            return AuthPollResult.success(parseTokenResponse(json));
        }
        try {
            JSONObject obj = new JSONObject(json != null && !json.isEmpty() ? json : "{}");
            String error = obj.optString("error", "");
            String desc = obj.optString("error_description", "");
            switch (error) {
                case "authorization_pending":
                    return AuthPollResult.pending();
                case "slow_down":
                    return AuthPollResult.slowDown();
                case "access_denied":
                    return AuthPollResult.accessDenied(desc.isEmpty() ? "Authorization was denied" : desc);
                case "expired_token":
                    return AuthPollResult.expiredToken(desc.isEmpty() ? "Device code expired" : desc);
                default:
                    String message = !desc.isEmpty() ? desc : ("OAuth token HTTP " + httpStatus);
                    return AuthPollResult.error(error.isEmpty() ? "http_" + httpStatus : error, message);
            }
        } catch (JSONException ex) {
            return AuthPollResult.error("parse_error", "Invalid OAuth token response (HTTP " + httpStatus + ")");
        }
    }

    public static TokenResponse parseTokenResponse(String json) throws IOException {
        try {
            JSONObject obj = new JSONObject(json);
            String accessToken = obj.optString("access_token", "");
            if (accessToken.isEmpty()) {
                throw new FeedException(FeedErrorKind.PARSE, 0, "OAuth response missing access_token");
            }
            return new TokenResponse(
                    accessToken,
                    obj.optString("refresh_token", ""),
                    obj.optInt("expires_in", 3600),
                    obj.optString("token_type", "Bearer"),
                    obj.optString("scope", "")
            );
        } catch (JSONException ex) {
            throw new FeedException(FeedErrorKind.PARSE, 0, "Invalid OAuth token JSON", ex);
        }
    }

    public static AccountInfo parseAccountInfo(String json) throws IOException {
        try {
            JSONObject obj = new JSONObject(json);
            String sub = obj.optString("sub", "");
            String name = obj.optString("name", "");
            String email = obj.optString("email", "");
            String picture = obj.optString("picture", "");
            if (name.isEmpty() && !email.isEmpty()) {
                name = email;
            }
            return new AccountInfo(sub, name, email, picture);
        } catch (JSONException ex) {
            throw new FeedException(FeedErrorKind.PARSE, 0, "Invalid account info JSON", ex);
        }
    }

    private static String extractOAuthErrorDescription(String body) {
        if (Helpers.isNullOrBlank(body)) {
            return "";
        }
        try {
            JSONObject obj = new JSONObject(body);
            String desc = obj.optString("error_description", "");
            if (!desc.isEmpty()) return desc;
            return obj.optString("error", "");
        } catch (JSONException ignored) {
            return "";
        }
    }
}
