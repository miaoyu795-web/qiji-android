package com.example.hello.data.local.dao;

import androidx.annotation.Nullable;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Transaction;
import androidx.room.Update;

import com.example.hello.data.local.entity.ForumPostEntity;

import java.util.List;

@Dao
public abstract class ForumPostDao {
    @Insert
    public abstract long insert(ForumPostEntity post);

    @Update
    public abstract int update(ForumPostEntity post);

    // 删帖时保留评论及回复关系，避免级联物理删除评论。
    @Transaction
    public int delete(ForumPostEntity post) {
        softDeleteComments(post.postId);
        return deletePost(post);
    }

    @Query("UPDATE comments SET isDeleted = 1 WHERE postId = :postId AND isDeleted = 0")
    protected abstract void softDeleteComments(String postId);

    @Delete
    protected abstract int deletePost(ForumPostEntity post);

    @Query("SELECT * FROM forum_posts ORDER BY createdAt DESC, postId")
    public abstract List<ForumPostEntity> loadAll();

    @Query("SELECT * FROM forum_posts ORDER BY createdAt DESC, rowid DESC LIMIT :limit OFFSET :offset")
    public abstract List<ForumPostEntity> loadPage(int limit, int offset);

    @Query("UPDATE forum_posts SET "
            + "likeCount = (SELECT COUNT(*) FROM post_likes WHERE postId = :postId), "
            + "commentCount = (SELECT COUNT(*) FROM comments WHERE postId = :postId AND isDeleted = 0) "
            + "WHERE postId = :postId")
    public abstract void refreshCounts(String postId);

    @Nullable
    @Query("SELECT * FROM forum_posts WHERE postId = :postId")
    public abstract ForumPostEntity loadById(String postId);
}
