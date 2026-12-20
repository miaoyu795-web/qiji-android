package com.example.hello.data.local.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import com.example.hello.data.local.entity.BestRecordEntity;
import com.example.hello.data.local.entity.MetricType;

import java.util.List;

@Dao
public interface BestRecordDao {
    @Insert
    long insert(BestRecordEntity record);

    @Update
    int update(BestRecordEntity record);

    @Query("SELECT * FROM best_records WHERE userId = :userId")
    List<BestRecordEntity> loadByUser(String userId);

    @Query("SELECT * FROM best_records WHERE userId = :userId AND metricType = :metricType")
    List<BestRecordEntity> loadByUserAndType(String userId, MetricType metricType);
}
