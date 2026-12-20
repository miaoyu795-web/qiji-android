package com.example.hello.domain.metrics;

import com.example.hello.domain.fit.RecordPoint;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

public class DistanceMetricsCalculatorTest {
    private final DistanceMetricsCalculator calculator = new DistanceMetricsCalculator();

    // 在赤道上向东，按已知弧长生成坐标。
    private static RecordPoint point(long seconds, double meters) {
        return new RecordPoint(seconds * 1000L, null, null, 0.0,
                Math.toDegrees(meters / 6371008.8), null, null);
    }

    @Test
    public void uniformSpeedCoversAllDefaultTargets() {
        List<RecordPoint> points = Arrays.asList(point(0, 0), point(123, 1230),
                point(5000, 50000), point(10000, 100000));
        List<DistanceBestRecord> results = calculator.calculateAll(points);
        double[] targets = {1000, 5000, 20000, 50000, 100000};
        assertEquals(targets.length, results.size());
        for (int i = 0; i < targets.length; i++) {
            DistanceBestRecord best = results.get(i);
            assertEquals(targets[i], best.targetMeters, 0);
            assertEquals(targets[i] / 10, best.durationSeconds, 0);
            assertEquals(0, best.startTimestamp);
            assertEquals((long) targets[i] * 100, best.endTimestamp);
        }
    }

    @Test
    public void accelerationInterpolatesStartInsideSlowerSegment() {
        List<RecordPoint> points = Arrays.asList(point(0, 0), point(100, 500), point(175, 1250));
        DistanceBestRecord best = calculator.calculateFastest(points, 1000).get();
        assertEquals(50000, best.startTimestamp);
        assertEquals(175000, best.endTimestamp);
        assertEquals(125, best.durationSeconds, 0);
    }

    @Test
    public void slowingDownInterpolatesEndAndExcludesInitialStop() {
        List<RecordPoint> points = Arrays.asList(point(0, 0), point(40, 0),
                point(115, 750), point(216, 1250));
        DistanceBestRecord best = calculator.calculateFastest(points, 1000).get();
        assertEquals(40000, best.startTimestamp);
        assertEquals(165500, best.endTimestamp);
        assertEquals(125.5, best.durationSeconds, 0);
    }

    @Test
    public void cumulativeDistanceIncludesReturnJourney() {
        List<RecordPoint> points = Arrays.asList(point(0, 0), point(50, 500), point(100, 0));
        List<DistanceBestRecord> results = calculator.calculateAll(points, new double[]{5000, 1000});
        assertEquals(1, results.size());
        assertEquals(100, results.get(0).durationSeconds, 0);
    }

    @Test
    public void insufficientOrInterruptedTrackReturnsEmpty() {
        assertFalse(calculator.calculateFastest(Collections.emptyList(), 1000).isPresent());
        assertFalse(calculator.calculateFastest(Arrays.asList(point(0, 0), point(100, 999)), 1000)
                .isPresent());
        RecordPoint missing = new RecordPoint(50000, null, null, null, null, null, null);
        assertFalse(calculator.calculateFastest(Arrays.asList(point(0, 0), missing, point(100, 1500)),
                1000).isPresent());
    }

    @Test(expected = IllegalArgumentException.class)
    public void invalidDistanceIsRejected() {
        calculator.calculateFastest(Collections.emptyList(), Double.NaN);
    }
}
