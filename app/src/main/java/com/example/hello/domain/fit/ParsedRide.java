package com.example.hello.domain.fit;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 距离为米，时长为秒，开始时间为 Unix 毫秒。 */
public final class ParsedRide {
    public final List<RecordPoint> points;
    public final double totalDistance;
    public final long totalDuration;
    public final long startTime;

    public ParsedRide(List<RecordPoint> points, double totalDistance, long totalDuration, long startTime) {
        this.points = Collections.unmodifiableList(new ArrayList<>(points));
        this.totalDistance = totalDistance;
        this.totalDuration = totalDuration;
        this.startTime = startTime;
    }
}
