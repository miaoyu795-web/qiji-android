package com.example.hello.data.local.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;

@Entity(
        tableName = "post_likes",
        primaryKeys = {"postId", "userId"},
        foreignKeys = @ForeignKey(entity = ForumPostEntity.class,
                parentColumns = "postId", childColumns = "postId",
                onDelete = ForeignKey.CASCADE)
)
public class LikeEntity {
    @NonNull public final String postId;
    @NonNull public final String userId;

    public long createdAt;

    public LikeEntity(@NonNull String postId, @NonNull String userId) {
        this.postId = postId;
        this.userId = userId;
    }
}
