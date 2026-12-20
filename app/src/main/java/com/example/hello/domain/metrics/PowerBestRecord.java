package com.example.hello.domain.metrics;

/** 时间戳为 Unix 毫秒，功率窗口左闭右开。 */
public final class PowerBestRecord {
    public final int windowSeconds;
    public final double averagePowerWatts;
    public final long startTimestamp;
    public final long endTimestamp;

    PowerBestRecord(int windowSeconds, double averagePowerWatts, long startTimestamp) {
        this.windowSeconds = windowSeconds;
        this.averagePowerWatts = averagePowerWatts;
        this.startTimestamp = startTimestamp;
        this.endTimestamp = startTimestamp + windowSeconds * 1000L;
    }
}
