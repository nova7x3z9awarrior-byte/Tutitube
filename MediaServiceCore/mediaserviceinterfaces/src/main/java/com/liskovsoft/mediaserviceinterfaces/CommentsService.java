package com.liskovsoft.mediaserviceinterfaces;

import com.liskovsoft.mediaserviceinterfaces.data.CommentItem;

import java.io.IOException;
import java.util.List;

public interface CommentsService {
    List<CommentItem> getComments(String videoId) throws IOException;
}
