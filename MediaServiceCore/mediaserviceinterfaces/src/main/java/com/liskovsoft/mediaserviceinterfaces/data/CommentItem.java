package com.liskovsoft.mediaserviceinterfaces.data;

public final class CommentItem {
    private final String mCommentId;
    private final String mAuthor;
    private final String mMessage;
    private final String mPublishedText;
    private final long mLikeCount;

    public CommentItem(
            String commentId,
            String author,
            String message,
            String publishedText,
            long likeCount
    ) {
        mCommentId = commentId != null ? commentId : "";
        mAuthor = author != null ? author : "";
        mMessage = message != null ? message : "";
        mPublishedText = publishedText != null ? publishedText : "";
        mLikeCount = Math.max(0L, likeCount);
    }

    public String getCommentId() { return mCommentId; }
    public String getAuthor() { return mAuthor; }
    public String getMessage() { return mMessage; }
    public String getPublishedText() { return mPublishedText; }
    public long getLikeCount() { return mLikeCount; }
}
