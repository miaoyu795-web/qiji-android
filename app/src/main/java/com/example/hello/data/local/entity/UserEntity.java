package com.example.hello.data.local.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "users")
public class UserEntity {
    @PrimaryKey
    @NonNull public final String userId;

    @Nullable public String displayName;
    @Nullable public String signature;
    @Nullable public String avatarUri;
    @Nullable public Double bodyMassKg;
    public boolean shareRides;
    public boolean shareBestRecords;
    public long updatedAt;

    public UserEntity(@NonNull String userId) {
        this.userId = userId;
    }
}
