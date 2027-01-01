package com.liskovsoft.mediaserviceinterfaces;

import com.liskovsoft.mediaserviceinterfaces.data.AccountInfo;
import com.liskovsoft.mediaserviceinterfaces.data.AuthPollResult;
import com.liskovsoft.mediaserviceinterfaces.data.AuthSession;
import com.liskovsoft.mediaserviceinterfaces.data.DeviceCodeResponse;
import com.liskovsoft.mediaserviceinterfaces.data.TokenResponse;
import java.io.IOException;

public interface SignInService {
    interface SessionListener {
        void onSessionChanged(AuthSession session);
    }

    boolean isSignedIn();
    AccountInfo getSelectedAccount();
    AuthSession getCurrentSession();
    String getAccessToken();
    default String getGrantedScope() { return ""; }
    default boolean hasRequiredYouTubeScope() { return false; }
    default boolean isReauthRequired() { return false; }
    default void markReauthorizationRequired(String rejectedScope) {}

    DeviceCodeResponse requestDeviceCode(String clientId) throws IOException;
    AuthPollResult pollForToken(String clientId, String clientSecret, String deviceCode) throws IOException;
    TokenResponse refreshAccessToken(String clientId, String clientSecret, String refreshToken) throws IOException;
    default TokenResponse refreshAccessToken(
            String clientId,
            String clientSecret,
            String refreshToken,
            String previousScope
    ) throws IOException {
        return refreshAccessToken(clientId, clientSecret, refreshToken);
    }
    AccountInfo fetchAccountInfo(String accessToken) throws IOException;

    void setSession(AuthSession session);
    void setSessionListener(SessionListener listener);
    void signOut();
}
