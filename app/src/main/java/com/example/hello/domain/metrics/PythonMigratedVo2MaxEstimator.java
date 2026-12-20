package com.example.hello.domain.metrics;

import androidx.annotation.Nullable;

/** 对应 vo2max_estimator 的计算与报告入口，未包含命令行交互。 */
public final class PythonMigratedVo2MaxEstimator implements Vo2MaxEstimator {
    // 与原字典的插入顺序一致：uth、fvc、ftp。
    private static final double[] WEIGHTS = {0.25, 0.20, 0.55};

    @Override
    public Vo2MaxResult estimate(Vo2MaxInput input) {
        Double uth = uth(input.maxHeartRate, input.restingHeartRate);
        Double fvc = fvc(input.fvcLiters, input.gender, input.bodyMassKg);
        Double ftp = ftp(input.ftpWatts, input.bodyMassKg, input.ftpFraction);
        Double coggan = coggan(input.best5MinPowerWatts, input.bodyMassKg);

        // Coggan 只作交叉验证，不参与融合或区间计算。
        Fusion fusion = fuse(uth, fvc, ftp);
        if (fusion == null) {
            // Python 的 fuse 返回 (None, None)，build_report 解包区间时失败。
            throw new IllegalStateException("No Uth, FVC or FTP estimate to form an interval");
        }
        // 即使跳过 FTP 公式，原报告仍然会对比例执行浮点格式化。
        requireNumber(input.ftpFraction, "ftpFraction");

        Double wattsPerKg = truthy(input.ftpWatts) && truthy(input.bodyMassKg)
                ? input.ftpWatts / input.bodyMassKg : null;
        Double efficiency = fusion.value != 0 && truthy(input.lactateThresholdHeartRate)
                && truthy(input.ftpWatts) ? input.ftpWatts / input.lactateThresholdHeartRate : null;
        return new Vo2MaxResult(fusion.value, "ml/kg/min", "PYTHON_MIGRATED", null,
                fusion.lower, fusion.upper, uth, fvc, ftp, coggan, wattsPerKg, efficiency);
    }

    private static boolean truthy(@Nullable Double value) {
        return value != null && value != 0.0;
    }

    private static double requireNumber(@Nullable Double value, String name) {
        if (value == null) {
            throw new IllegalArgumentException(name + " is missing");
        }
        return value;
    }

    @Nullable
    private static Double uth(Double maximum, Double resting) {
        if (!truthy(maximum) || !truthy(resting) || resting <= 0) {
            return null;
        }
        return 15.3 * (maximum / resting);
    }

    @Nullable
    private static Double fvc(Double liters, String gender, Double mass) {
        if (liters == null || liters <= 0) {
            return null;
        }
        double sexCode = "m".equals(gender) || "male".equals(gender)
                || "男".equals(gender) || "M".equals(gender) ? 1.0 : 0.0;
        double absolute = liters * 0.61 + sexCode * 0.86 + 0.13;
        if (requireNumber(mass, "bodyMassKg") <= 0) {
            return null;
        }
        return absolute / mass * 1000.0;
    }

    @Nullable
    private static Double ftp(Double watts, Double mass, Double fraction) {
        if (!truthy(watts) || !truthy(mass) || mass <= 0) {
            return null;
        }
        if (requireNumber(fraction, "ftpFraction") == 0) {
            throw new ArithmeticException("float division by zero");
        }
        double mapWatts = watts / fraction;
        return 10.8 * mapWatts / mass + 7.0;
    }

    @Nullable
    private static Double coggan(Double watts, Double mass) {
        if (watts == null || requireNumber(mass, "bodyMassKg") <= 0) {
            return null;
        }
        return 16.6 + 8.87 * (watts / mass);
    }

    @Nullable
    private static Fusion fuse(Double uth, Double fvc, Double ftp) {
        Double[] values = {uth, fvc, ftp};
        PythonSum weights = new PythonSum();
        for (int i = 0; i < values.length; i++) {
            if (values[i] != null) {
                weights.add(WEIGHTS[i]);
            }
        }
        double total = weights.value();
        if (total == 0) {
            return null;
        }
        PythonSum weighted = new PythonSum();
        Double lower = null;
        Double upper = null;
        for (int i = 0; i < values.length; i++) {
            Double value = values[i];
            if (value == null) {
                continue;
            }
            weighted.add(value * WEIGHTS[i]);
            // 保留 Python min/max 首个候选值的比较语义（含 NaN 及有符号零）。
            if (lower == null || value < lower) {
                lower = value;
            }
            if (upper == null || value > upper) {
                upper = value;
            }
        }
        return new Fusion(weighted.value() / total, lower, upper);
    }

    private static final class Fusion {
        final double value;
        final double lower;
        final double upper;

        Fusion(double value, double lower, double upper) {
            this.value = value;
            this.lower = lower;
            this.upper = upper;
        }
    }

    /** 对齐 CPython 3.12 浮点 sum 的补偿求和和非有限值处理。 */
    private static final class PythonSum {
        private double sum;
        private double correction;

        void add(double term) {
            double next = sum + term;
            correction += Math.abs(sum) >= Math.abs(term)
                    ? (sum - next) + term : (term - next) + sum;
            sum = next;
        }

        double value() {
            return correction != 0 && Double.isFinite(correction) ? sum + correction : sum;
        }
    }
}
