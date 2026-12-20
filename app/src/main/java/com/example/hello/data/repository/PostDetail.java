package com.example.hello.data.repository;

import com.example.hello.data.local.entity.ForumPostEntity;
import com.example.hello.data.local.entity.PostImageEntity;

import java.util.Collections;
import java.util.List;

/** 帖子及图片的同一事务快照。计数位于 post.likeCount 和 post.commentCount。 */
public final class PostDetail {
    public final ForumPostEntity post;
    public final List<PostImageEntity> images;

    PostDetail(ForumPostEntity post, List<PostImageEntity> images) {
        this.post = post;
        this.images = Collections.unmodifiableList(images);
    }
}
