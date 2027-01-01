package com.liskovsoft.mediaserviceinterfaces;

import com.liskovsoft.mediaserviceinterfaces.data.AccountInfo;
import com.liskovsoft.mediaserviceinterfaces.data.DeviceCodeResponse;

import java.io.IOException;

public interface SignInService {
    boolean isSignedIn();

    AccountInfo getSelectedAccount();

    DeviceCodeResponse requestDeviceCode(String clientId) throws IOException;

    void signOut();
}
