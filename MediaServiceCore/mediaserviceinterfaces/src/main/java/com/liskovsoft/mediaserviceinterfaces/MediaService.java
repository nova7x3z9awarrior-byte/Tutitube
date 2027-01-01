package com.liskovsoft.mediaserviceinterfaces;

public interface MediaService {
    ContentService getContentService();

    MediaItemService getMediaItemService();

    SignInService getSignInService();

    SponsorBlockService getSponsorBlockService();

    DeArrowService getDeArrowService();

    DislikeService getDislikeService();

    CommentsService getCommentsService();
}
