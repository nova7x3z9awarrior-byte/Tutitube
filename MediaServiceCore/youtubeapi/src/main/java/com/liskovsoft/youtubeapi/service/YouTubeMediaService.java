package com.liskovsoft.youtubeapi.service;

import com.liskovsoft.mediaserviceinterfaces.CommentsService;
import com.liskovsoft.mediaserviceinterfaces.ContentService;
import com.liskovsoft.mediaserviceinterfaces.DeArrowService;
import com.liskovsoft.mediaserviceinterfaces.DislikeService;
import com.liskovsoft.mediaserviceinterfaces.MediaItemService;
import com.liskovsoft.mediaserviceinterfaces.MediaService;
import com.liskovsoft.mediaserviceinterfaces.SignInService;
import com.liskovsoft.mediaserviceinterfaces.SponsorBlockService;
import com.liskovsoft.googlecommon.common.constants.ConstantsService;
import com.liskovsoft.youtubeapi.block.SponsorBlockServiceImpl;
import com.liskovsoft.youtubeapi.common.helpers.ServiceHttpClient;
import com.liskovsoft.youtubeapi.dearrow.DeArrowServiceImpl;
import com.liskovsoft.youtubeapi.dislike.ReturnYouTubeDislikeServiceImpl;

/**
 * Thread-safe root service entry point mirroring SmartTube's YouTubeMediaService.
 */
public final class YouTubeMediaService implements MediaService {
    private static volatile YouTubeMediaService sInstance;

    private final ContentService mContentService;
    private final MediaItemService mMediaItemService;
    private final SignInService mSignInService;
    private final ConstantsService mConstantsService;
    private final SponsorBlockService mSponsorBlockService;
    private final DeArrowService mDeArrowService;
    private final DislikeService mDislikeService;
    private final CommentsService mCommentsService;

    private YouTubeMediaService() {
        ServiceHttpClient client = new ServiceHttpClient();
        mContentService = new YouTubeContentService(client);
        mMediaItemService = new YouTubeMediaItemService(client);
        mSignInService = new YouTubeSignInService(client);
        mConstantsService = new ConstantsService(client);
        mContentService.setAuthTokenProvider(mSignInService::getAccessToken);
        mMediaItemService.setAuthTokenProvider(mSignInService::getAccessToken);
        mMediaItemService.setVisitorDataProvider(((YouTubeContentService) mContentService)::getVisitorData);
        mSponsorBlockService = new SponsorBlockServiceImpl(client);
        mDeArrowService = new DeArrowServiceImpl(client);
        mDislikeService = new ReturnYouTubeDislikeServiceImpl(client);
        mCommentsService = new YouTubeCommentsService(client);
    }

    public static YouTubeMediaService instance() {
        if (sInstance == null) {
            synchronized (YouTubeMediaService.class) {
                if (sInstance == null) {
                    sInstance = new YouTubeMediaService();
                }
            }
        }
        return sInstance;
    }

    @Override public ContentService getContentService() { return mContentService; }
    @Override public MediaItemService getMediaItemService() { return mMediaItemService; }
    @Override public SignInService getSignInService() { return mSignInService; }
    public ConstantsService getConstantsService() { return mConstantsService; }
    @Override public SponsorBlockService getSponsorBlockService() { return mSponsorBlockService; }
    @Override public DeArrowService getDeArrowService() { return mDeArrowService; }
    @Override public DislikeService getDislikeService() { return mDislikeService; }
    @Override public CommentsService getCommentsService() { return mCommentsService; }
}
