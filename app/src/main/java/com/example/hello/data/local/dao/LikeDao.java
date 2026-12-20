package com.example.hello.data.local.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.example.hello.data.local.entity.LikeEntity;

@Dao
public interface LikeDao {
    /** 重复点赞返回 -1，不覆盖首次点赞时间。 */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long insert(LikeEntity like);

    @Query("DELETE FROM post_likes WHERE postId = :postId AND userId = :userId")
    int delete(String postId, String userId);

    @Query("SELECT COUNT(*) FROM post_likes WHERE postId = :postId")
    int countByPost(String postId);

    @Query("SELECT EXISTS(SELECT 1 FROM post_likes WHERE postId = :postId AND userId = :userId)")
    boolean exists(String postId, String userId);
}
