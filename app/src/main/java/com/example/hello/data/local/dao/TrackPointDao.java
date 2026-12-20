package com.example.hello.data.local.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import com.example.hello.data.dto.LatLngDto;
import com.example.hello.data.local.entity.TrackPointEntity;

import java.util.List;

@Dao
public interface TrackPointDao {
    @Insert
    void insertAll(List<TrackPointEntity> points);

    @Query("SELECT * FROM track_points WHERE rideId = :rideId ORDER BY timestamp ASC, id ASC")
    List<TrackPointEntity> loadByRide(String rideId);

    @Query("SELECT latitude, longitude FROM track_points WHERE rideId = :rideId "
            + "AND latitude BETWEEN -90 AND 90 AND longitude BETWEEN -180 AND 180 "
            + "ORDER BY timestamp ASC, id ASC")
    List<LatLngDto> loadPolyline(String rideId);

    @Query("DELETE FROM track_points WHERE rideId = :rideId")
    int deleteByRide(String rideId);
}
