package com.example.hello.data.repository;

import androidx.room.Room;

import com.example.hello.data.local.AppDatabase;
import com.example.hello.data.local.entity.CommentEntity;
import com.example.hello.data.local.entity.ForumPostEntity;
import com.example.hello.data.local.entity.PostImageEntity;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.NoSuchElementException;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class ForumRepositoryTest {
    private AppDatabase db;
    private ForumRepository alice;
    private ForumRepository bob;
    private String id;

    @Before
    public void open() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase.class)
                .allowMainThreadQueries().build();
        alice = new ForumRepository(db, "alice");
        bob = new ForumRepository(db, "bob");
        id = alice.createPost("alice", "Title", "Body").postId;
    }

    @After
    public void close() {
        db.close();
    }

    private void assertCounts(int likes, int comments) {
        ForumPostEntity post = bob.getPostDetail(id).get().post;
        assertEquals(likes, post.likeCount);
        assertEquals(comments, post.commentCount);
        assertEquals(likes, db.likeDao().countByPost(id));
        assertEquals(comments, db.commentDao().loadByPost(id).size());
    }

    @Test
    public void repeatedToggleKeepsEachUsersStateAndCounts() {
        assertTrue(bob.toggleLike(id, "bob"));
        assertCounts(1, 0);
        assertTrue(alice.toggleLike(id, "alice"));
        assertCounts(2, 0);
        assertFalse(bob.toggleLike(id, "bob"));
        assertFalse(db.likeDao().exists(id, "bob"));
        assertTrue(db.likeDao().exists(id, "alice"));
        assertCounts(1, 0);
        assertFalse(alice.toggleLike(id, "alice"));
        assertCounts(0, 0);
        assertTrue(bob.toggleLike(id, "bob"));
        assertCounts(1, 0);
    }

    @Test
    public void softDeleteHidesOnlyParentAndNeverDoubleDecrements() {
        bob.toggleLike(id, "bob");
        CommentEntity parent = alice.addComment(id, "alice", "parent", null);
        CommentEntity reply = bob.addComment(id, "bob", "reply", parent.commentId);
        assertCounts(1, 2);
        assertTrue(alice.deleteComment(parent.commentId));
        assertFalse(alice.deleteComment(parent.commentId));
        assertCounts(1, 1);
        assertEquals(reply.commentId, bob.loadComments(id).get(0).commentId);
        assertDeletedRow(parent.commentId);
        assertThrows(IllegalArgumentException.class,
                () -> bob.addComment(id, "bob", "late", parent.commentId));
        assertTrue(bob.deleteComment(reply.commentId));
        assertTrue(alice.loadComments(id).isEmpty());
        assertCounts(1, 0);
    }

    private void assertDeletedRow(String commentId) {
        try (android.database.Cursor rows = db.getOpenHelper().getReadableDatabase().query(
                "SELECT isDeleted FROM comments WHERE commentId = ?", new Object[]{commentId})) {
            assertTrue(rows.moveToFirst());
            assertEquals(1, rows.getInt(0));
        }
    }

    @Test
    public void paginationUsesCreationTimeWithStableTies() {
        ForumPostEntity oldest = alice.createPost("alice", "old", "body");
        oldest.createdAt = 1;
        db.forumPostDao().update(oldest);
        ForumPostEntity tied = bob.createPost("bob", "tie", "body");
        tied.createdAt = db.forumPostDao().loadById(id).createdAt;
        db.forumPostDao().update(tied);
        List<ForumPostEntity> first = bob.listPosts(2, 0);
        assertEquals(2, first.size());
        assertEquals(tied.postId, first.get(0).postId);
        assertEquals(id, first.get(1).postId);
        assertEquals(oldest.postId, alice.listPosts(1, 2).get(0).postId);
        assertTrue(alice.listPosts(2, 3).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> alice.listPosts(-1, 0));
    }

    @Test
    public void imageOrderContinuesAcrossBatchesWithoutCopyingFiles() {
        alice.addImages(id, Arrays.asList("z.jpg", "a.jpg"));
        assertThrows(IllegalArgumentException.class,
                () -> alice.addImages(id, Arrays.asList("ignored.jpg", " ")));
        alice.addImages(id, Collections.singletonList("b.jpg"));
        List<PostImageEntity> images = bob.getPostDetail(id).get().images;
        assertEquals(3, images.size());
        assertEquals("z.jpg", images.get(0).localPath);
        assertEquals("a.jpg", images.get(1).localPath);
        assertEquals("b.jpg", images.get(2).localPath);
        for (int i = 0; i < images.size(); i++) {
            assertEquals(i, images.get(i).sortOrder);
        }
    }

    @Test
    public void editingAndDeletingPostKeepsCountsAndSoftDeletesComments() {
        CommentEntity comment = bob.addComment(id, "bob", "hello", null);
        bob.toggleLike(id, "bob");
        alice.addImages(id, Collections.singletonList("image.jpg"));
        alice.updatePost(id, "new", "edited");
        assertEquals("edited", bob.getPostDetail(id).get().post.content);
        assertCounts(1, 1);
        assertTrue(alice.deletePost(id));
        assertFalse(alice.deletePost(id));
        assertFalse(bob.getPostDetail(id).isPresent());
        assertTrue(bob.loadComments(id).isEmpty());
        assertDeletedRow(comment.commentId);
        assertEquals(0, db.likeDao().countByPost(id));
        assertTrue(db.postImageDao().loadByPost(id).isEmpty());
        assertThrows(NoSuchElementException.class, () -> bob.addComment(id, "bob", "late", null));
    }

    @Test
    public void authorChecksAndCrossPostRepliesRejectInvalidWrites() {
        CommentEntity comment = alice.addComment(id, "alice", "hello", null);
        String other = bob.createPost("bob", "other", "body").postId;
        assertThrows(IllegalArgumentException.class,
                () -> bob.addComment(other, "bob", "reply", comment.commentId));
        assertThrows(SecurityException.class, () -> bob.deleteComment(comment.commentId));
        assertThrows(SecurityException.class, () -> bob.updatePost(id, "a", "b"));
        assertThrows(SecurityException.class, () -> bob.deletePost(id));
        assertThrows(SecurityException.class, () -> bob.toggleLike(id, "alice"));
        assertThrows(SecurityException.class, () -> bob.addImages(id, Collections.singletonList("x")));
        assertThrows(SecurityException.class, () -> new ForumRepository(db, " "));
        assertCounts(0, 1);
    }

    @Test
    public void failedCounterUpdateRollsBackLikeAndComment() {
        db.getOpenHelper().getWritableDatabase().execSQL(
                "CREATE TRIGGER reject_count BEFORE UPDATE ON forum_posts "
                        + "BEGIN SELECT RAISE(ABORT, 'reject update'); END");
        assertThrows(android.database.sqlite.SQLiteException.class, () -> alice.toggleLike(id, "alice"));
        assertThrows(android.database.sqlite.SQLiteException.class,
                () -> bob.addComment(id, "bob", "comment", null));
        assertCounts(0, 0);
    }
}
