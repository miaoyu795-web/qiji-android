package com.example.hello.data.local.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
        tableName = "best_records",
        indices = @Index({"userId", "metricType"})
)
public class BestRecordEntity {
    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull public final String userId;
    @NonNull public final String rideId;
    @NonNull public final MetricType metricType;

    public double value;
    public long achievedAt;
    @Nullable public String unit;

    public BestRecordEntity(@NonNull String userId,
            @NonNull String rideId,
            @NonNull MetricType metricType) {
        this.userId = userId;
        this.rideId = rideId;
        this.metricType = metricType;
    }
}
