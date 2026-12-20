package com.example.hello.domain.metrics;

import androidx.annotation.Nullable;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

/** 保留未舍入值。原脚本的区间是参与融合的估算值范围，没有单独的置信分数。 */
public final class Vo2MaxResult {
    public final double value;
    public final String unit;
    public final String method;
    @Nullable public final Double confidence;
    @Nullable public final Double confidenceLower;
    @Nullable public final Double confidenceUpper;
    @Nullable public final Double uthValue;
    @Nullable public final Double fvcValue;
    @Nullable public final Double ftpValue;
    @Nullable public final Double cogganValue;
    @Nullable public final Double wattsPerKg;
    @Nullable public final Double efficiencyFactor;

    public Vo2MaxResult(double value, String unit, String method, double confidence) {
        this(value, unit, method, confidence, null, null, null, null, null, null, null, null);
    }

    Vo2MaxResult(double value, String unit, String method, @Nullable Double confidence,
                 @Nullable Double lower, @Nullable Double upper,
                 @Nullable Double uth, @Nullable Double fvc, @Nullable Double ftp,
                 @Nullable Double coggan, @Nullable Double wattsPerKg, @Nullable Double efficiencyFactor) {
        this.value = value;
        this.unit = unit;
        this.method = method;
        this.confidence = confidence;
        this.confidenceLower = lower;
        this.confidenceUpper = upper;
        this.uthValue = uth;
        this.fvcValue = fvc;
        this.ftpValue = ftp;
        this.cogganValue = coggan;
        this.wattsPerKg = wattsPerKg;
        this.efficiencyFactor = efficiencyFactor;
    }

    /** 对齐原脚本 --json 字段。仅输出阶段将假值估算映射为 null。 */
    public Map<String, Object> toPythonJsonFields() {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("method_uth", displayedEstimate(uthValue));
        fields.put("method_fvc", displayedEstimate(fvcValue));
        fields.put("method_ftp", displayedEstimate(ftpValue));
        fields.put("method_coggan", displayedEstimate(cogganValue));
        fields.put("fused", displayedEstimate(value));
        fields.put("confidence_interval", value == 0 || confidenceLower == null || confidenceUpper == null
                ? null : Arrays.asList(round(confidenceLower, 1), round(confidenceUpper, 1)));
        fields.put("w_per_kg", wattsPerKg == null ? null : round(wattsPerKg, 2));
        return fields;
    }

    @Nullable
    private static Double displayedEstimate(@Nullable Double estimate) {
        return estimate == null || estimate == 0 ? null : round(estimate, 1);
    }

    private static double round(double number, int digits) {
        if (!Double.isFinite(number)) {
            return number;
        }
        // Python round 基于实际二进制浮点值，不能先转为最短十进制字符串。
        double rounded = new BigDecimal(number).setScale(digits, RoundingMode.HALF_EVEN).doubleValue();
        return Math.copySign(rounded, number);
    }
}
