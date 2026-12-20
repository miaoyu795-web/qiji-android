package com.example.hello.domain.metrics;

import com.example.hello.domain.fit.RecordPoint;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;

public final class PowerMetricsCalculator {
    private static final int[] WINDOWS = {1, 3, 5, 10, 480, 1200};
    private static final long MAX_SAMPLE_GAP_MS = 5000L;

    public List<PowerBestRecord> calculateAll(List<RecordPoint> points) {
        return calculateAll(points, WINDOWS);
    }

    /** 按请求顺序返回，跳过数据不足的窗口。 */
    public List<PowerBestRecord> calculateAll(List<RecordPoint> points, int[] windowsSeconds) {
        List<PowerBestRecord> results = new ArrayList<>();
        for (int window : windowsSeconds) {
            calculateBest(points, window).ifPresent(results::add);
        }
        return results;
    }

    /**
     * 1 秒取原始峰值。其余窗口以首个样本为起点，每秒采用最近一次读数。
     * 末次读数代表一秒。缺失功率或超过 5 秒的采样间断会切断窗口。
     */
    public Optional<PowerBestRecord> calculateBest(List<RecordPoint> points, int windowSeconds) {
        if (windowSeconds <= 0) {
            throw new IllegalArgumentException("windowSeconds must be positive");
        }
        if (points.isEmpty()) {
            return Optional.empty();
        }

        ArrayDeque<Integer> window = new ArrayDeque<>();
        long sum = 0;
        long bestSum = -1;
        long bestStart = 0;
        Iterator<RecordPoint> samples = points.iterator();
        RecordPoint current = samples.next();
        long tick = current.timestamp;
        while (current != null) {
            RecordPoint next = samples.hasNext() ? samples.next() : null;
            if (next != null && next.timestamp <= current.timestamp) {
                throw new IllegalArgumentException("Timestamps must be strictly increasing");
            }
            if (current.timestamp > Long.MAX_VALUE - 1000L) {
                throw new IllegalArgumentException("Timestamp cannot represent a full second");
            }
            if (current.power != null && current.power < 0) {
                throw new IllegalArgumentException("Power must be non-negative");
            }
            if (windowSeconds == 1) {
                if (current.power != null && current.power > bestSum) {
                    bestSum = current.power;
                    bestStart = current.timestamp;
                }
                current = next;
                continue;
            }

            boolean gap = next != null && next.timestamp - current.timestamp > MAX_SAMPLE_GAP_MS;
            // 段末只保留完整一秒的格点，不能把亚秒尾段向上取整。
            long limit = next == null || gap ? current.timestamp + 1L : next.timestamp;
            if (current.power == null) {
                window.clear();
                sum = 0;
            }
            for (; tick < limit; tick += 1000L) {
                if (current.power == null) {
                    continue;
                }
                window.addLast(current.power);
                sum += current.power;
                if (window.size() > windowSeconds) {
                    sum -= window.removeFirst();
                }
                if (window.size() == windowSeconds && sum > bestSum) {
                    bestSum = sum;
                    bestStart = tick - (windowSeconds - 1) * 1000L;
                }
            }
            if (gap) {
                window.clear();
                sum = 0;
                tick = next.timestamp;
            }
            current = next;
        }
        return bestSum < 0 ? Optional.empty()
                : Optional.of(new PowerBestRecord(windowSeconds, (double) bestSum / windowSeconds, bestStart));
    }
}
