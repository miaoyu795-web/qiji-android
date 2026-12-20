package com.example.hello.domain.metrics;

import androidx.annotation.Nullable;

/** 功率使用 W，心率使用 bpm。null 对应 Python None，默认值只在未设置时生效。 */
public final class Vo2MaxInput {
    @Nullable public final Double bodyMassKg;
    @Nullable public final Double best20MinPowerWatts;
    @Nullable public final Double ftpWatts;
    @Nullable public final Double maxHeartRate;
    @Nullable public final Double restingHeartRate;
    @Nullable public final Double fvcLiters;
    @Nullable public final String gender;
    @Nullable public final Double ftpFraction;
    @Nullable public final Double best5MinPowerWatts;
    @Nullable public final Double heightCm;
    @Nullable public final Double lactateThresholdHeartRate;

    /** 兼容原有调用。20 分钟功率仅保留为输入信息，不用于填补缺失的 FTP。 */
    public Vo2MaxInput(double bodyMassKg, double best20MinPowerWatts, double ftpWatts,
                       @Nullable Integer maxHeartRate, @Nullable Integer restingHeartRate) {
        this(builder().bodyMassKg(bodyMassKg).best20MinPowerWatts(best20MinPowerWatts)
                .ftpWatts(ftpWatts)
                .maxHeartRate(maxHeartRate == null ? null : maxHeartRate.doubleValue())
                .restingHeartRate(restingHeartRate == null ? null : restingHeartRate.doubleValue()));
    }

    private Vo2MaxInput(Builder builder) {
        bodyMassKg = builder.bodyMassKg;
        best20MinPowerWatts = builder.best20MinPowerWatts;
        ftpWatts = builder.ftpWatts;
        maxHeartRate = builder.maxHeartRate;
        restingHeartRate = builder.restingHeartRate;
        fvcLiters = builder.fvcLiters;
        gender = builder.gender;
        ftpFraction = builder.ftpFraction;
        best5MinPowerWatts = builder.best5MinPowerWatts;
        heightCm = builder.heightCm;
        lactateThresholdHeartRate = builder.lactateThresholdHeartRate;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private Double bodyMassKg;
        private Double best20MinPowerWatts;
        private Double ftpWatts;
        private Double maxHeartRate;
        private Double restingHeartRate;
        private Double fvcLiters;
        private String gender = "m";
        private Double ftpFraction = 0.76;
        private Double best5MinPowerWatts;
        private Double heightCm;
        private Double lactateThresholdHeartRate;

        public Builder bodyMassKg(@Nullable Double value) {
            bodyMassKg = value;
            return this;
        }

        public Builder best20MinPowerWatts(@Nullable Double value) {
            best20MinPowerWatts = value;
            return this;
        }

        public Builder ftpWatts(@Nullable Double value) {
            ftpWatts = value;
            return this;
        }

        public Builder maxHeartRate(@Nullable Double value) {
            maxHeartRate = value;
            return this;
        }

        public Builder restingHeartRate(@Nullable Double value) {
            restingHeartRate = value;
            return this;
        }

        public Builder fvcLiters(@Nullable Double value) {
            fvcLiters = value;
            return this;
        }

        public Builder gender(@Nullable String value) {
            gender = value;
            return this;
        }

        public Builder ftpFraction(@Nullable Double value) {
            ftpFraction = value;
            return this;
        }

        public Builder best5MinPowerWatts(@Nullable Double value) {
            best5MinPowerWatts = value;
            return this;
        }

        public Builder heightCm(@Nullable Double value) {
            heightCm = value;
            return this;
        }

        public Builder lactateThresholdHeartRate(@Nullable Double value) {
            lactateThresholdHeartRate = value;
            return this;
        }

        public Vo2MaxInput build() {
            return new Vo2MaxInput(this);
        }
    }
}
