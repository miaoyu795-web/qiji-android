package com.example.hello.data.repository;

import androidx.annotation.Nullable;

import com.example.hello.data.local.AppDatabase;
import com.example.hello.data.local.entity.CommentEntity;
import com.example.hello.data.local.entity.ForumPostEntity;
import com.example.hello.data.local.entity.LikeEntity;
import com.example.hello.data.local.entity.PostImageEntity;
import com.example.hello.domain.privacy.PrivacyPolicyEngine;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** 同步调用，需在工作线程运行。每个登录会话使用独立实例，切换账号后重新创建。 */
public final class ForumRepository {
    private final AppDatabase db;
    private final String currentUserId;
    private final PrivacyPolicyEngine policy = new PrivacyPolicyEngine();

    public ForumRepository(AppDatabase db, String currentUserId) {
        this.db = Objects.requireNonNull(db);
        this.currentUserId = currentUserId;
        requireAccess();
    }

    private void requireAccess() {
        if (!policy.canViewForum(currentUserId)) {
            throw new SecurityException("Forum access denied");
        }
    }

    private void requireAuthor(String authorUserId) {
        if (!policy.canManageForumContent(currentUserId, authorUserId)) {
            throw new SecurityException("Author mismatch");
        }
    }

    private ForumPostEntity requirePost(String postId) {
        requireAccess();
        ForumPostEntity post = db.forumPostDao().loadById(postId);
        if (post == null) {
            throw new NoSuchElementException("Post not found");
        }
        return post;
    }

    public ForumPostEntity createPost(String authorUserId, String title, String content) {
        requireAuthor(authorUserId);
        ForumPostEntity post = new ForumPostEntity(UUID.randomUUID().toString(), authorUserId);
        post.title = title;
        post.content = content;
        post.createdAt = System.currentTimeMillis();
        post.updatedAt = post.createdAt;
        db.forumPostDao().insert(post);
        return post;
    }

    public ForumPostEntity updatePost(String postId, String title, String content) {
        return db.runInTransaction(() -> {
            ForumPostEntity post = requirePost(postId);
            requireAuthor(post.authorUserId);
            post.title = title;
            post.content = content;
            post.updatedAt = System.currentTimeMillis();
            db.forumPostDao().update(post);
            return post;
        });
    }

    /** 删帖时评论软删除，外键级联清除点赞和图片关联，不删除本地文件。 */
    public boolean deletePost(String postId) {
        requireAccess();
        return db.runInTransaction(() -> {
            ForumPostEntity post = db.forumPostDao().loadById(postId);
            if (post == null) {
                return false;
            }
            requireAuthor(post.authorUserId);
            return db.forumPostDao().delete(post) == 1;
        });
    }

    public List<ForumPostEntity> listPosts(int limit, int offset) {
        requireAccess();
        if (limit < 0 || offset < 0) {
            throw new IllegalArgumentException("Negative pagination parameter");
        }
        return db.forumPostDao().loadPage(limit, offset);
    }

    public Optional<PostDetail> getPostDetail(String postId) {
        requireAccess();
        return db.runInTransaction(() -> {
            ForumPostEntity post = db.forumPostDao().loadById(postId);
            if (post == null) {
                return Optional.empty();
            }
            return Optional.of(new PostDetail(post, db.postImageDao().loadByPost(postId)));
        });
    }

    /** 返回操作后的点赞状态。计数以关联表的实际行数为准。 */
    public boolean toggleLike(String postId, String userId) {
        requireAuthor(userId);
        return db.runInTransaction(() -> {
            requirePost(postId);
            boolean liked = db.likeDao().delete(postId, userId) == 0;
            if (liked) {
                LikeEntity like = new LikeEntity(postId, userId);
                like.createdAt = System.currentTimeMillis();
                db.likeDao().insert(like);
            }
            db.forumPostDao().refreshCounts(postId);
            return liked;
        });
    }

    public CommentEntity addComment(String postId, String authorUserId, String content,
                                    @Nullable String parentCommentId) {
        requireAuthor(authorUserId);
        return db.runInTransaction(() -> {
            requirePost(postId);
            if (parentCommentId != null) {
                CommentEntity parent = db.commentDao().loadActive(parentCommentId);
                if (parent == null || !parent.postId.equals(postId)) {
                    throw new IllegalArgumentException("Invalid parent comment");
                }
            }
            CommentEntity comment = new CommentEntity(UUID.randomUUID().toString(), postId, authorUserId);
            comment.parentCommentId = parentCommentId;
            comment.content = content;
            comment.createdAt = System.currentTimeMillis();
            db.commentDao().insert(comment);
            db.forumPostDao().refreshCounts(postId);
            return comment;
        });
    }

    public boolean deleteComment(String commentId) {
        requireAccess();
        return db.runInTransaction(() -> {
            CommentEntity comment = db.commentDao().loadActive(commentId);
            if (comment == null) {
                return false;
            }
            requireAuthor(comment.authorUserId);
            if (db.commentDao().softDelete(commentId) == 0) {
                return false;
            }
            db.forumPostDao().refreshCounts(comment.postId);
            return true;
        });
    }

    public void addImages(String postId, List<String> localPaths) {
        db.runInTransaction(() -> {
            requireAuthor(requirePost(postId).authorUserId);
            int order = db.postImageDao().nextSortOrder(postId);
            List<PostImageEntity> images = new ArrayList<>(localPaths.size());
            for (String path : localPaths) {
                if (path == null || path.trim().isEmpty()) {
                    throw new IllegalArgumentException("Missing local image path");
                }
                PostImageEntity image = new PostImageEntity(UUID.randomUUID().toString(), postId, path);
                image.sortOrder = order++;
                images.add(image);
            }
            db.postImageDao().insertAll(images);
        });
    }

    public List<CommentEntity> loadComments(String postId) {
        requireAccess();
        return db.commentDao().loadByPost(postId);
    }
}
