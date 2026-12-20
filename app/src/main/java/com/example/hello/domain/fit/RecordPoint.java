package com.example.hello.domain.fit;

/** Unix 毫秒、瓦、次/分、十进制度、米/秒、米。缺失的测量值用 null 表示。 */
public final class RecordPoint {
    public final long timestamp;
    public final Integer power;
    public final Integer heartRate;
    public final Double latitude;
    public final Double longitude;
    public final Double speed;
    public final Double altitude;

    public RecordPoint(long timestamp, Integer power, Integer heartRate, Double latitude,
                       Double longitude, Double speed, Double altitude) {
        this.timestamp = timestamp;
        this.power = power;
        this.heartRate = heartRate;
        this.latitude = latitude;
        this.longitude = longitude;
        this.speed = speed;
        this.altitude = altitude;
    }
}
