package com.example.hello.data.local.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
        tableName = "comments",
        indices = @Index({"postId", "isDeleted", "createdAt"})
)
public class CommentEntity {
    @PrimaryKey
    @NonNull public final String commentId;
    @NonNull public final String postId;
    @NonNull public final String authorUserId;

    @Nullable public String content;
    @Nullable public String parentCommentId;
    public long createdAt;
    public boolean isDeleted;

    public CommentEntity(@NonNull String commentId,
            @NonNull String postId,
            @NonNull String authorUserId) {
        this.commentId = commentId;
        this.postId = postId;
        this.authorUserId = authorUserId;
    }
}
