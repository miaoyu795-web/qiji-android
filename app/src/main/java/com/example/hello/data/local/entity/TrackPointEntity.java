package com.example.hello.data.local.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** 缺失的采样值保留为 null，避免与实际零值混淆。 */
@Entity(
        tableName = "track_points",
        foreignKeys = @ForeignKey(entity = RideEntity.class,
                parentColumns = "rideId", childColumns = "rideId",
                onDelete = ForeignKey.CASCADE),
        indices = @Index({"rideId", "timestamp"})
)
public class TrackPointEntity {
    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull public final String rideId;

    public long timestamp;
    @Nullable public Double latitude;
    @Nullable public Double longitude;
    @Nullable public Double altitude;
    @Nullable public Double speed;
    @Nullable public Integer powerWatts;
    @Nullable public Integer heartRate;
    @Nullable public Double bearing;

    public TrackPointEntity(@NonNull String rideId) {
        this.rideId = rideId;
    }
}
