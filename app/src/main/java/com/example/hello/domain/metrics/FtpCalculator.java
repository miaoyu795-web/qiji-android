package com.example.hello.domain.metrics;

import java.util.Optional;

public final class FtpCalculator {
    private static final int TWENTY_MINUTES_SECONDS = 20 * 60;

    public double estimateFtp(double best20MinPowerWatts) {
        return best20MinPowerWatts * 0.95;
    }

    /** 仅使用 20 分钟记录。缺失记录与有效的零瓦记录分别处理。 */
    public Optional<Double> estimateFtp(Optional<PowerBestRecord> best20MinRecord) {
        return best20MinRecord
                .filter(record -> record.windowSeconds == TWENTY_MINUTES_SECONDS)
                .map(record -> estimateFtp(record.averagePowerWatts));
    }
}
