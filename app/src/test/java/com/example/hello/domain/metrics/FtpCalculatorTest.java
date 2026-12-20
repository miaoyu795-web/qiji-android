package com.example.hello.domain.metrics;

import org.junit.Test;

import java.util.Collections;
import java.util.Optional;

import static org.junit.Assert.assertEquals;

public class FtpCalculatorTest {
    private final FtpCalculator calculator = new FtpCalculator();

    @Test
    public void estimatesWithoutRounding() {
        assertEquals(238.45, calculator.estimateFtp(251.0), 1e-9);
    }

    @Test
    public void estimatesFromTwentyMinuteRecord() {
        PowerBestRecord record = new PowerBestRecord(1200, 300, 0);
        assertEquals(Optional.of(285.0), calculator.estimateFtp(Optional.of(record)));
    }

    @Test
    public void missingTwentyMinuteRecordReturnsEmpty() {
        Optional<PowerBestRecord> missing = new PowerMetricsCalculator()
                .calculateBest(Collections.emptyList(), 1200);
        assertEquals(Optional.empty(), calculator.estimateFtp(missing));
    }

    @Test
    public void shorterWindowCannotSubstituteForTwentyMinutes() {
        PowerBestRecord record = new PowerBestRecord(480, 300, 0);
        assertEquals(Optional.empty(), calculator.estimateFtp(Optional.of(record)));
    }

    @Test
    public void zeroWattsIsNotMissing() {
        PowerBestRecord record = new PowerBestRecord(1200, 0, 0);
        assertEquals(Optional.of(0.0), calculator.estimateFtp(Optional.of(record)));
    }
}
