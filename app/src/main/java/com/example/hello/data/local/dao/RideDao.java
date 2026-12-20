package com.example.hello.data.local.dao;

import androidx.annotation.Nullable;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import com.example.hello.data.local.entity.RideEntity;

import java.util.List;

@Dao
public interface RideDao {
    @Insert
    long insert(RideEntity ride);

    @Query("SELECT * FROM rides WHERE userId = :userId ORDER BY startTime DESC, rideId")
    List<RideEntity> loadByUser(String userId);

    @Nullable
    @Query("SELECT * FROM rides WHERE rideId = :rideId")
    RideEntity loadById(String rideId);
}
