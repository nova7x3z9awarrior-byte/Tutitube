package com.liskovsoft.youtubeapi.service;

import com.liskovsoft.mediaserviceinterfaces.CommentsService;
import com.liskovsoft.mediaserviceinterfaces.data.CommentItem;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.youtubeapi.common.helpers.ServiceHttpClient;
import com.liskovsoft.youtubeapi.service.internal.InnerTubeConfig;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.Collections;
import java.util.List;

/**
 * Comments endpoint wrapper backed by InnerTube /next.
 */
public final class YouTubeCommentsService implements CommentsService {
    private final ServiceHttpClient mHttpClient;

    public YouTubeCommentsService(ServiceHttpClient httpClient) {
        mHttpClient = httpClient;
    }

    @Override
    public List<CommentItem> getComments(String videoId) throws IOException {
        String cleanId = Helpers.sanitizeVideoId(videoId);
        if (cleanId == null) {
            throw new IOException("Invalid YouTube video ID");
        }
        try {
            JSONObject request = InnerTubeConfig.buildPlayerRequest(cleanId);
            ServiceHttpClient.Response response = mHttpClient.postJson(InnerTubeConfig.NEXT_URL, request.toString());
            if (!response.isSuccessful()) {
                throw new IOException("InnerTube next HTTP " + response.code);
            }
            return Collections.emptyList();
        } catch (JSONException ex) {
            throw new IOException("Failed to build comments request", ex);
        }
    }
}
