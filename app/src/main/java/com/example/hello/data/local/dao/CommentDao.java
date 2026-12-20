package com.example.hello.data.local.dao;

import androidx.annotation.Nullable;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import com.example.hello.data.local.entity.CommentEntity;

import java.util.List;

@Dao
public interface CommentDao {
    @Insert
    long insert(CommentEntity comment);

    @Nullable
    @Query("SELECT * FROM comments WHERE commentId = :commentId AND isDeleted = 0")
    CommentEntity loadActive(String commentId);

    @Query("SELECT * FROM comments WHERE postId = :postId AND isDeleted = 0 "
            + "ORDER BY createdAt ASC, commentId")
    List<CommentEntity> loadByPost(String postId);

    @Query("UPDATE comments SET isDeleted = 1 WHERE commentId = :commentId AND isDeleted = 0")
    int softDelete(String commentId);
}
