package com.example.hello.data.local.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import com.example.hello.data.local.entity.PostImageEntity;

import java.util.List;

@Dao
public interface PostImageDao {
    @Insert
    void insertAll(List<PostImageEntity> images);

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM post_images WHERE postId = :postId")
    int nextSortOrder(String postId);

    @Query("SELECT * FROM post_images WHERE postId = :postId ORDER BY sortOrder ASC, imageId")
    List<PostImageEntity> loadByPost(String postId);
}
