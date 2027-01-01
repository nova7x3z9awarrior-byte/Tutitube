package com.liskovsoft.youtubeapi.service;

import com.liskovsoft.mediaserviceinterfaces.SignInService;
import com.liskovsoft.mediaserviceinterfaces.data.AccountInfo;
import com.liskovsoft.mediaserviceinterfaces.data.DeviceCodeResponse;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.youtubeapi.common.helpers.ServiceHttpClient;
import com.liskovsoft.youtubeapi.service.internal.InnerTubeConfig;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.net.URLEncoder;

/**
 * OAuth 2.0 device-code sign-in service without hardcoded client secrets or mock tokens.
 */
public final class YouTubeSignInService implements SignInService {
    private final ServiceHttpClient mHttpClient;
    private volatile AccountInfo mSelectedAccount;

    public YouTubeSignInService(ServiceHttpClient httpClient) {
        mHttpClient = httpClient;
    }

    @Override
    public boolean isSignedIn() {
        return mSelectedAccount != null;
    }

    @Override
    public AccountInfo getSelectedAccount() {
        return mSelectedAccount;
    }

    @Override
    public DeviceCodeResponse requestDeviceCode(String clientId) throws IOException {
        if (Helpers.isNullOrBlank(clientId)) {
            throw new IOException("OAuth client ID is required to start device-code sign-in");
        }
        String form = "client_id=" + URLEncoder.encode(clientId.trim(), "UTF-8")
                + "&scope=" + URLEncoder.encode(InnerTubeConfig.OAUTH_SCOPE, "UTF-8");
        ServiceHttpClient.Response response = mHttpClient.postForm(InnerTubeConfig.OAUTH_DEVICE_CODE_URL, form);
        if (!response.isSuccessful()) {
            throw new IOException("OAuth device-code HTTP " + response.code);
        }
        return parseDeviceCode(response.body);
    }

    @Override
    public void signOut() {
        mSelectedAccount = null;
    }

    public static DeviceCodeResponse parseDeviceCode(String json) throws IOException {
        try {
            JSONObject obj = new JSONObject(json);
            return new DeviceCodeResponse(
                    obj.optString("device_code", ""),
                    obj.optString("user_code", ""),
                    obj.optString("verification_url", ""),
                    obj.optInt("expires_in", 0),
                    obj.optInt("interval", 5)
            );
        } catch (JSONException ex) {
            throw new IOException("Invalid device-code JSON", ex);
        }
    }
}
