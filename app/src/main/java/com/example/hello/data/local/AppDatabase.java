package com.example.hello.data.local;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

import com.example.hello.data.local.dao.BestRecordDao;
import com.example.hello.data.local.dao.CommentDao;
import com.example.hello.data.local.dao.ForumPostDao;
import com.example.hello.data.local.dao.LikeDao;
import com.example.hello.data.local.dao.PostImageDao;
import com.example.hello.data.local.dao.RideDao;
import com.example.hello.data.local.dao.TrackPointDao;
import com.example.hello.data.local.dao.UserDao;
import com.example.hello.data.local.entity.BestRecordEntity;
import com.example.hello.data.local.entity.CommentEntity;
import com.example.hello.data.local.entity.ForumPostEntity;
import com.example.hello.data.local.entity.LikeEntity;
import com.example.hello.data.local.entity.PostImageEntity;
import com.example.hello.data.local.entity.RideEntity;
import com.example.hello.data.local.entity.TrackPointEntity;
import com.example.hello.data.local.entity.UserEntity;

/**
 * 本地存储。时间戳采用 Unix 毫秒，骑行时长采用秒。
 * DAO 不做访问授权，向他人展示数据前必须经过 PrivacyPolicyEngine。
 */
@Database(
        entities = {
                UserEntity.class,
                RideEntity.class,
                TrackPointEntity.class,
                BestRecordEntity.class,
                ForumPostEntity.class,
                CommentEntity.class,
                LikeEntity.class,
                PostImageEntity.class
        },
        version = 1,
        exportSchema = false
)
public abstract class AppDatabase extends RoomDatabase {
    private static volatile AppDatabase instance;

    public static AppDatabase getInstance(Context context) {
        AppDatabase current = instance;
        if (current == null) {
            synchronized (AppDatabase.class) {
                current = instance;
                if (current == null) {
                    current = Room.databaseBuilder(context.getApplicationContext(),
                            AppDatabase.class, "riding_social.db").build();
                    instance = current;
                }
            }
        }
        return current;
    }

    public abstract UserDao userDao();

    public abstract RideDao rideDao();

    public abstract TrackPointDao trackPointDao();

    public abstract BestRecordDao bestRecordDao();

    public abstract ForumPostDao forumPostDao();

    public abstract CommentDao commentDao();

    public abstract LikeDao likeDao();

    public abstract PostImageDao postImageDao();
}
