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

    DeviceCodeResponse requestDeviceCode(String clientId) throws IOException;
    AuthPollResult pollForToken(String clientId, String clientSecret, String deviceCode) throws IOException;
    TokenResponse refreshAccessToken(String clientId, String clientSecret, String refreshToken) throws IOException;
    AccountInfo fetchAccountInfo(String accessToken) throws IOException;

    void setSession(AuthSession session);
    void setSessionListener(SessionListener listener);
    void signOut();
}
