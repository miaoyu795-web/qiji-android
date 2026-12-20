package com.example.hello.data.local.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
        tableName = "forum_posts",
        indices = @Index({"createdAt"})
)
public class ForumPostEntity {
    @PrimaryKey
    @NonNull public final String postId;
    @NonNull public final String authorUserId;

    @Nullable public String title;
    @Nullable public String content;
    public long createdAt;
    public long updatedAt;
    public int likeCount;
    public int commentCount;

    public ForumPostEntity(@NonNull String postId, @NonNull String authorUserId) {
        this.postId = postId;
        this.authorUserId = authorUserId;
    }
}
