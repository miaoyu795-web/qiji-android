package com.example.hello.domain.metrics;

import com.example.hello.domain.fit.RecordPoint;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class DistanceMetricsCalculator {
    private static final double[] TARGETS = {1000, 5000, 20000, 50000, 100000};
    private static final double EARTH_RADIUS_METERS = 6371008.8;
    private static final double EPSILON_METERS = 1e-7;

    public Optional<DistanceBestRecord> calculateFastest(List<RecordPoint> points, double targetMeters) {
        return new Track(points).fastest(targetMeters);
    }

    public List<DistanceBestRecord> calculateAll(List<RecordPoint> points) {
        return calculateAll(points, TARGETS);
    }

    /** 所有目标复用同一条累计距离曲线。按请求顺序返回，跳过未完成的距离。 */
    public List<DistanceBestRecord> calculateAll(List<RecordPoint> points, double[] targets) {
        Track track = new Track(points);
        List<DistanceBestRecord> results = new ArrayList<>();
        for (double target : targets) {
            track.fastest(target).ifPresent(results::add);
        }
        return results;
    }

    private static boolean hasPosition(RecordPoint point) {
        return point.latitude != null && point.longitude != null
                && Math.abs(point.latitude) <= 90 && Math.abs(point.longitude) <= 180;
    }

    private static double metersBetween(RecordPoint a, RecordPoint b) {
        double lat1 = Math.toRadians(a.latitude);
        double lat2 = Math.toRadians(b.latitude);
        double sinLat = Math.sin((lat2 - lat1) / 2);
        double sinLon = Math.sin(Math.toRadians(b.longitude - a.longitude) / 2);
        double h = sinLat * sinLat + Math.cos(lat1) * Math.cos(lat2) * sinLon * sinLon;
        return 2 * EARTH_RADIUS_METERS * Math.asin(Math.sqrt(Math.min(1, h)));
    }

    private static final class Track {
        private final long[] times;
        private final double[] meters;

        Track(List<RecordPoint> points) {
            times = new long[points.size()];
            meters = new double[points.size()];
            int i = 0;
            RecordPoint previous = null;
            for (RecordPoint point : points) {
                if (i > 0 && point.timestamp <= times[i - 1]) {
                    throw new IllegalArgumentException("Timestamps must be strictly increasing");
                }
                times[i] = point.timestamp;
                if (!hasPosition(point)) {
                    // 不跨越缺失的坐标连线。
                    meters[i] = Double.NaN;
                    previous = null;
                } else {
                    meters[i] = previous == null ? 0 : meters[i - 1] + metersBetween(previous, point);
                    previous = point;
                }
                i++;
            }
        }

        // 分段匀速时，最短窗口至少有一端落在采样点上，需分别检查两种情况。
        Optional<DistanceBestRecord> fastest(double target) {
            if (!Double.isFinite(target) || target <= EPSILON_METERS) {
                throw new IllegalArgumentException("Target must be a positive distance in meters");
            }
            int first = 0;
            int left = 0;
            long bestStart = 0;
            long bestDuration = Long.MAX_VALUE;
            for (int right = 0; right < meters.length; right++) {
                if (Double.isNaN(meters[right])) {
                    first = left = right + 1;
                    continue;
                }
                // 固定起点，求第一次达到目标距离的时刻。
                while (left < right && meters[right] - meters[left] + EPSILON_METERS >= target) {
                    long end = timeAt(right - 1, meters[left] + target);
                    long duration = end - times[left];
                    if (duration < bestDuration) {
                        bestDuration = duration;
                        bestStart = times[left];
                    }
                    left++;
                }
                // 固定终点，求最晚可出发的时刻。停车时取重新出发的一端。
                if (left > first) {
                    long start = timeAt(left - 1, meters[right] - target);
                    long duration = times[right] - start;
                    if (duration < bestDuration || (duration == bestDuration && start < bestStart)) {
                        bestDuration = duration;
                        bestStart = start;
                    }
                }
            }
            return bestDuration == Long.MAX_VALUE ? Optional.empty()
                    : Optional.of(new DistanceBestRecord(target, bestStart, bestStart + bestDuration));
        }

        private long timeAt(int index, double distance) {
            double fraction = (distance - meters[index]) / (meters[index + 1] - meters[index]);
            fraction = Math.max(0, Math.min(1, fraction));
            return times[index] + Math.round(fraction * (times[index + 1] - times[index]));
        }
    }
}
