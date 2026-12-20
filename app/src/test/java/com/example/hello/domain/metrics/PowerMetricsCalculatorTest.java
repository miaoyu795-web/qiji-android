package com.example.hello.domain.metrics;

import com.example.hello.domain.fit.RecordPoint;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

public class PowerMetricsCalculatorTest {
    private final PowerMetricsCalculator calculator = new PowerMetricsCalculator();

    private static RecordPoint point(long millis, Integer watts) {
        return new RecordPoint(millis, watts, null, null, null, null, null);
    }

    @Test
    public void constantPowerCoversEveryDefaultWindowAndKeepsEarliestTie() {
        List<RecordPoint> points = new ArrayList<>();
        for (int i = 0; i < 1200; i++) {
            points.add(point(123 + i * 1000L, 240));
        }
        List<PowerBestRecord> results = calculator.calculateAll(points);
        int[] windows = {1, 3, 5, 10, 480, 1200};
        assertEquals(windows.length, results.size());
        for (int i = 0; i < windows.length; i++) {
            PowerBestRecord best = results.get(i);
            assertEquals(windows[i], best.windowSeconds);
            assertEquals(240, best.averagePowerWatts, 0);
            assertEquals(123, best.startTimestamp);
            assertEquals(123 + windows[i] * 1000L, best.endTimestamp);
        }
    }

    @Test
    public void stepFindsBestWindowIncludingLastSecond() {
        List<RecordPoint> points = Arrays.asList(point(0, 80), point(1000, 90),
                point(2000, 300), point(3000, 301), point(4000, 300));
        PowerBestRecord best = calculator.calculateBest(points, 3).get();
        assertEquals(901.0 / 3, best.averagePowerWatts, 1e-9);
        assertEquals(2000, best.startTimestamp);
        assertEquals(5000, best.endTimestamp);
    }

    @Test
    public void irregularSamplesUseOneReadingPerSecondAndRawPeak() {
        List<RecordPoint> points = Arrays.asList(point(0, 100), point(400, 500),
                point(900, 120), point(3000, 300), point(4000, 0));
        List<PowerBestRecord> results = calculator.calculateAll(points, new int[]{3, 1, 6});
        assertEquals(2, results.size());
        assertEquals(180, results.get(0).averagePowerWatts, 0);
        assertEquals(1000, results.get(0).startTimestamp);
        assertEquals(500, results.get(1).averagePowerWatts, 0);
        assertEquals(400, results.get(1).startTimestamp);
    }

    @Test
    public void missingReadingsAndLongGapsBreakWindowsButZeroCounts() {
        List<RecordPoint> points = Arrays.asList(point(0, 900), point(1000, null),
                point(2000, 900), point(60000, 0), point(61000, 150), point(62000, 150));
        PowerBestRecord best = calculator.calculateBest(points, 3).get();
        assertEquals(100, best.averagePowerWatts, 0);
        assertEquals(60000, best.startTimestamp);
        assertFalse(calculator.calculateBest(points, 5).isPresent());
    }

    @Test
    public void fractionalTailDoesNotCreateAnExtraSecond() {
        List<RecordPoint> points = Arrays.asList(point(0, 100), point(1500, 300));
        assertFalse(calculator.calculateBest(points, 3).isPresent());
        assertEquals(300, calculator.calculateBest(points, 1).get().averagePowerWatts, 0);
    }

    @Test
    public void insufficientDurationReturnsEmpty() {
        assertFalse(calculator.calculateBest(Collections.emptyList(), 1).isPresent());
        assertFalse(calculator.calculateBest(Arrays.asList(point(0, 100), point(1000, 200)), 3)
                .isPresent());
    }

    @Test(expected = IllegalArgumentException.class)
    public void duplicateTimestampsAreRejected() {
        calculator.calculateBest(Arrays.asList(point(0, 20), point(0, 30)), 1);
    }
}
