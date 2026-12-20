package com.example.hello.domain.metrics;

/** 时间戳为 Unix 毫秒，插值边界四舍五入到毫秒。 */
public final class DistanceBestRecord {
    public final double targetMeters;
    public final double durationSeconds;
    public final long startTimestamp;
    public final long endTimestamp;

    DistanceBestRecord(double targetMeters, long startTimestamp, long endTimestamp) {
        this.targetMeters = targetMeters;
        this.startTimestamp = startTimestamp;
        this.endTimestamp = endTimestamp;
        this.durationSeconds = (endTimestamp - startTimestamp) / 1000.0;
    }
}
