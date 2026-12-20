package com.example.hello.data.local.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
        tableName = "rides",
        indices = @Index({"userId", "startTime"})
)
public class RideEntity {
    @PrimaryKey
    @NonNull public final String rideId;
    @NonNull public final String userId;

    public long startTime;
    public long endTime;
    public double totalDistanceMeters;
    public long totalDurationSeconds;
    @Nullable public String sourceFileName;
    public boolean isPublic;
    public long importedAt;

    public RideEntity(@NonNull String rideId, @NonNull String userId) {
        this.rideId = rideId;
        this.userId = userId;
    }
}
