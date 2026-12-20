package com.example.hello.data.local;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.database.Cursor;

import androidx.room.Room;

import com.example.hello.data.local.dao.CommentDao;
import com.example.hello.data.local.dao.LikeDao;
import com.example.hello.data.local.dao.TrackPointDao;
import com.example.hello.data.local.entity.BestRecordEntity;
import com.example.hello.data.local.entity.CommentEntity;
import com.example.hello.data.local.entity.ForumPostEntity;
import com.example.hello.data.local.entity.LikeEntity;
import com.example.hello.data.local.entity.MetricType;
import com.example.hello.data.local.entity.PostImageEntity;
import com.example.hello.data.local.entity.RideEntity;
import com.example.hello.data.local.entity.TrackPointEntity;
import com.example.hello.data.local.entity.UserEntity;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class AppDatabaseTest {
    private AppDatabase db;

    @Before
    public void openDatabase() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase.class)
                .allowMainThreadQueries()
                .build();
    }

    @After
    public void closeDatabase() {
        db.close();
    }

    private static TrackPointEntity point(String rideId, long timestamp) {
        TrackPointEntity point = new TrackPointEntity(rideId);
        point.timestamp = timestamp;
        return point;
    }

    @Test
    public void sharingDefaultsToPrivateAndUpdatesPersist() {
        UserEntity user = new UserEntity("u1");
        db.userDao().insert(user);
        UserEntity stored = db.userDao().loadById("u1");
        assertNotNull(stored);
        assertFalse(stored.shareRides);
        assertFalse(stored.shareBestRecords);

        stored.shareBestRecords = true;
        assertEquals(1, db.userDao().update(stored));
        UserEntity updated = db.userDao().loadById("u1");
        assertNotNull(updated);
        assertTrue(updated.shareBestRecords);
        assertFalse(updated.shareRides);

        db.rideDao().insert(new RideEntity("r1", "u1"));
        RideEntity ride = db.rideDao().loadById("r1");
        assertNotNull(ride);
        assertFalse(ride.isPublic);
        assertTrue(db.rideDao().loadByUser("other").isEmpty());
    }

    @Test
    public void trackPointsAreFilteredByRideAndSortedByTimestamp() {
        db.rideDao().insert(new RideEntity("r1", "u1"));
        db.rideDao().insert(new RideEntity("r2", "u1"));
        TrackPointDao dao = db.trackPointDao();
        dao.insertAll(Arrays.asList(point("r1", 30), point("r1", 10),
                point("r2", 15), point("r1", 20)));

        List<TrackPointEntity> points = dao.loadByRide("r1");
        assertEquals(3, points.size());
        assertEquals(10, points.get(0).timestamp);
        assertEquals(20, points.get(1).timestamp);
        assertEquals(30, points.get(2).timestamp);
        assertEquals(3, dao.deleteByRide("r1"));
        assertEquals(1, dao.loadByRide("r2").size());
    }

    @Test
    public void onlyOneLikePerUserAndPost() {
        db.forumPostDao().insert(new ForumPostEntity("p1", "u1"));
        LikeDao dao = db.likeDao();
        assertTrue(dao.insert(new LikeEntity("p1", "u1")) > 0);
        assertEquals(-1L, dao.insert(new LikeEntity("p1", "u1")));
        assertEquals(1, dao.countByPost("p1"));
        assertTrue(dao.exists("p1", "u1"));
        assertTrue(dao.insert(new LikeEntity("p1", "u2")) > 0);
        assertEquals(2, dao.countByPost("p1"));
        assertEquals(1, dao.delete("p1", "u1"));
        assertFalse(dao.exists("p1", "u1"));
        assertTrue(dao.exists("p1", "u2"));
    }

    @Test
    public void softDeleteHidesCommentButKeepsRowAndReplies() {
        db.forumPostDao().insert(new ForumPostEntity("p1", "u1"));
        CommentDao dao = db.commentDao();
        CommentEntity first = new CommentEntity("c2", "p1", "u1");
        first.createdAt = 10;
        CommentEntity reply = new CommentEntity("c1", "p1", "u1");
        reply.createdAt = 20;
        reply.parentCommentId = first.commentId;
        dao.insert(reply);
        dao.insert(first);
        assertEquals("c2", dao.loadByPost("p1").get(0).commentId);

        assertEquals(1, dao.softDelete(first.commentId));
        List<CommentEntity> visible = dao.loadByPost("p1");
        assertEquals(1, visible.size());
        assertEquals("c1", visible.get(0).commentId);
        assertSoftDeleted("c2");
    }

    private void assertSoftDeleted(String commentId) {
        try (Cursor rows = db.getOpenHelper().getReadableDatabase()
                .query("SELECT isDeleted FROM comments WHERE commentId = ?", new Object[]{commentId})) {
            assertTrue(rows.moveToFirst());
            assertEquals(1, rows.getInt(0));
        }
    }

    @Test
    public void deletingPostPreservesSoftDeletedCommentsAndOtherPosts() {
        ForumPostEntity older = new ForumPostEntity("a", "u1");
        ForumPostEntity newer = new ForumPostEntity("b", "u1");
        newer.createdAt = 10;
        db.forumPostDao().insert(older);
        db.forumPostDao().insert(newer);
        db.commentDao().insert(new CommentEntity("c1", "a", "u1"));
        db.commentDao().insert(new CommentEntity("c2", "b", "u1"));
        assertEquals("b", db.forumPostDao().loadAll().get(0).postId);
        assertEquals(1, db.forumPostDao().delete(newer));
        assertNull(db.forumPostDao().loadById("b"));
        assertSoftDeleted("c2");
        assertEquals(1, db.commentDao().loadByPost("a").size());
    }

    @Test
    public void postImagesStorePathsInDisplayOrderWithoutByteArrays() {
        for (Field field : PostImageEntity.class.getDeclaredFields()) {
            assertNotEquals(field.getName(), byte[].class, field.getType());
        }
        db.forumPostDao().insert(new ForumPostEntity("p1", "u1"));
        PostImageEntity last = new PostImageEntity("a", "p1", "last.jpg");
        last.sortOrder = 2;
        PostImageEntity first = new PostImageEntity("b", "p1", "first.jpg");
        first.sortOrder = 1;
        db.postImageDao().insertAll(Arrays.asList(last, first));
        List<PostImageEntity> images = db.postImageDao().loadByPost("p1");
        assertEquals("first.jpg", images.get(0).localPath);
        assertEquals("last.jpg", images.get(1).localPath);
    }

    @Test
    public void allMetricTypesRoundTripAndFilterByUserAndType() {
        db.rideDao().insert(new RideEntity("r1", "u1"));
        for (MetricType type : MetricType.values()) {
            db.bestRecordDao().insert(new BestRecordEntity("u1", "r1", type));
            List<BestRecordEntity> records = db.bestRecordDao().loadByUserAndType("u1", type);
            assertEquals(1, records.size());
            assertEquals(type, records.get(0).metricType);
        }
        assertTrue(db.bestRecordDao().loadByUserAndType("other", MetricType.FTP).isEmpty());
    }
}
