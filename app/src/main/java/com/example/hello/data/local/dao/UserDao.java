package com.example.hello.data.local.dao;

import androidx.annotation.Nullable;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import com.example.hello.data.local.entity.UserEntity;

@Dao
public interface UserDao {
    @Insert
    long insert(UserEntity user);

    @Update
    int update(UserEntity user);

    @Nullable
    @Query("SELECT * FROM users WHERE userId = :userId")
    UserEntity loadById(String userId);
}
