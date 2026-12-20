package com.example.hello.data.local.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
        tableName = "post_images",
        foreignKeys = @ForeignKey(entity = ForumPostEntity.class,
                parentColumns = "postId", childColumns = "postId",
                onDelete = ForeignKey.CASCADE),
        indices = @Index({"postId", "sortOrder"})
)
public class PostImageEntity {
    @PrimaryKey
    @NonNull public final String imageId;
    @NonNull public final String postId;
    @NonNull public final String localPath;

    public int sortOrder;

    public PostImageEntity(@NonNull String imageId,
            @NonNull String postId,
            @NonNull String localPath) {
        this.imageId = imageId;
        this.postId = postId;
        this.localPath = localPath;
    }
}
