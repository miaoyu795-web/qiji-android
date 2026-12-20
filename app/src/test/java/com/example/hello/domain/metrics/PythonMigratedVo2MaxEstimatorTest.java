package com.example.hello.domain.metrics;

import org.junit.Test;

import java.util.Arrays;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

/** 基准来自原始 vo2max_estimator(1).py 在 CPython 3.12.14 的函数及 --json 输出。 */
public class PythonMigratedVo2MaxEstimatorTest {
    private final Vo2MaxEstimator estimator = new PythonMigratedVo2MaxEstimator();

    private static Vo2MaxInput.Builder heartOnly() {
        return Vo2MaxInput.builder().maxHeartRate(190.0).restingHeartRate(50.0);
    }

    @Test
    public void fullReportRetainsUnroundedEstimatesAndPythonJsonFields() {
        Vo2MaxResult result = estimator.estimate(Vo2MaxInput.builder()
                .maxHeartRate(202.0).restingHeartRate(53.0).ftpWatts(280.0)
                .bodyMassKg(69.0).fvcLiters(6.0).best5MinPowerWatts(370.0)
                .heightCm(189.0).lactateThresholdHeartRate(181.0).build());

        assertEquals("PYTHON_MIGRATED", result.method);
        assertEquals("ml/kg/min", result.unit);
        assertEquals(63.62280989594578, result.value, 0.0);
        assertEquals(58.31320754716982, result.uthValue, 0.0);
        assertEquals(67.3913043478261, result.fvcValue, 0.0);
        assertEquals(64.6659038901602, result.ftpValue, 0.0);
        assertEquals(64.16376811594202, result.cogganValue, 0.0);
        assertEquals(4.057971014492754, result.wattsPerKg, 0.0);
        assertEquals(1.5469613259668509, result.efficiencyFactor, 0.0);
        assertNull(result.confidence);
        assertEquals(result.uthValue, result.confidenceLower);
        assertEquals(result.fvcValue, result.confidenceUpper);

        Map<String, Object> json = result.toPythonJsonFields();
        assertEquals(7, json.size());
        assertEquals(58.3, json.get("method_uth"));
        assertEquals(67.4, json.get("method_fvc"));
        assertEquals(64.7, json.get("method_ftp"));
        assertEquals(64.2, json.get("method_coggan"));
        assertEquals(63.6, json.get("fused"));
        assertEquals(Arrays.asList(58.3, 67.4), json.get("confidence_interval"));
        assertEquals(4.06, json.get("w_per_kg"));
    }

    @Test
    public void matchesPython312CompensatedSumExactly() {
        Vo2MaxResult result = estimator.estimate(Vo2MaxInput.builder().bodyMassKg(58.0)
                .maxHeartRate(202.0).restingHeartRate(53.0).ftpWatts(280.0).fvcLiters(6.0).build());
        assertEquals(72.1941821045783, result.value, 0.0);
    }

    @Test
    public void heartRateAloneDoesNotNeedMassOrInferFtpFromTwentyMinutePower() {
        Vo2MaxResult result = estimator.estimate(heartOnly().best20MinPowerWatts(300.0).build());
        assertEquals(58.14, result.value, 0.0);
        assertNull(result.ftpValue);
        assertNull(result.fvcValue);
        assertNull(result.cogganValue);
        assertNull(result.wattsPerKg);
        assertNull(result.efficiencyFactor);
        assertEquals(Arrays.asList(58.1, 58.1), result.toPythonJsonFields().get("confidence_interval"));
        assertEquals(58.14, estimator.estimate(heartOnly().bodyMassKg(0.0).build()).value, 0.0);
    }

    @Test
    public void customFtpFractionAndHalfEvenRounding() {
        Vo2MaxResult result = estimator.estimate(Vo2MaxInput.builder()
                .ftpWatts(245.0).bodyMassKg(70.0).ftpFraction(0.8).build());
        assertEquals(54.25, result.value, 0.0);
        assertEquals(54.2, result.toPythonJsonFields().get("fused"));
        assertEquals(3.5, result.wattsPerKg, 0.0);
        Vo2MaxResult precise = estimator.estimate(Vo2MaxInput.builder().bodyMassKg(1.0)
                .maxHeartRate(185.0).restingHeartRate(50.0).ftpWatts(2.675).build());
        assertEquals(2.67, precise.toPythonJsonFields().get("w_per_kg"));
    }

    @Test
    public void zeroFiveMinutePowerIsPresentButExcludedFromFusion() {
        Vo2MaxResult result = estimator.estimate(Vo2MaxInput.builder()
                .bodyMassKg(60.0).fvcLiters(4.5).gender("f").best5MinPowerWatts(0.0).build());
        assertEquals(16.6, result.cogganValue, 0.0);
        assertEquals(47.91666666666667, result.fvcValue, 0.0);
        assertEquals(47.916666666666664, result.value, 0.0);
        assertEquals(result.fvcValue, result.confidenceLower);
        assertEquals(result.fvcValue, result.confidenceUpper);
    }

    @Test
    public void genderMatchingIsExactAndExplicitNullDiffersFromDefault() {
        Vo2MaxInput.Builder input = heartOnly().bodyMassKg(60.0).fvcLiters(4.5);
        assertEquals(59.96666666666666, estimator.estimate(input.build()).value, 0.0);
        for (String gender : new String[]{"m", "male", "男", "M"}) {
            assertEquals(62.25, estimator.estimate(input.gender(gender).build()).fvcValue, 0.0);
        }
        for (String gender : new String[]{null, "Male", "f"}) {
            assertEquals(53.596296296296295, estimator.estimate(input.gender(gender).build()).value, 0.0);
        }
    }

    @Test
    public void fractionalHeartRatesAndZeroFtpUseTwoMethods() {
        Vo2MaxResult result = estimator.estimate(Vo2MaxInput.builder()
                .maxHeartRate(180.5).restingHeartRate(49.5).ftpWatts(0.0)
                .bodyMassKg(65.0).fvcLiters(4.8).gender("Male").build());
        assertEquals(51.90435120435121, result.value, 0.0);
        assertNull(result.ftpValue);
        assertNull(result.wattsPerKg);
    }

    @Test
    public void zeroEstimateCountsInFusionButIsNullInJson() {
        Vo2MaxResult result = estimator.estimate(heartOnly()
                .ftpWatts(-7.0).bodyMassKg(10.8).ftpFraction(1.0).build());
        assertEquals(0.0, result.ftpValue, 0.0);
        assertEquals(18.16875, result.value, 0.0);
        assertNull(result.toPythonJsonFields().get("method_ftp"));
        assertEquals(Arrays.asList(0.0, 58.1), result.toPythonJsonFields().get("confidence_interval"));

        Vo2MaxResult zero = estimator.estimate(Vo2MaxInput.builder()
                .ftpWatts(-7.0).bodyMassKg(10.8).ftpFraction(1.0).build());
        assertEquals(0.0, zero.value, 0.0);
        assertNull(zero.toPythonJsonFields().get("fused"));
        assertNull(zero.toPythonJsonFields().get("confidence_interval"));
    }

    @Test
    public void preservesNegativeInputsAndOriginalShortCircuits() {
        Vo2MaxResult result = estimator.estimate(Vo2MaxInput.builder().maxHeartRate(-100.0)
                .restingHeartRate(50.0).bodyMassKg(70.0).ftpWatts(-1.0).ftpFraction(-0.76).build());
        assertEquals(-4.610432330827067, result.value, 0.0);
        Vo2MaxResult ftpOnly = estimator.estimate(Vo2MaxInput.builder().maxHeartRate(180.0)
                .restingHeartRate(0.0).ftpWatts(280.0).bodyMassKg(70.0)
                .fvcLiters(-1.0).best5MinPowerWatts(-5.0).build());
        assertNull(ftpOnly.uthValue);
        assertNull(ftpOnly.fvcValue);
        assertEquals(63.84210526315789, ftpOnly.value, 0.0);
        assertEquals(15.966428571428573, ftpOnly.cogganValue, 0.0);
    }

    @Test
    public void noPrimaryMethodFailsEvenWithCoggan() {
        assertThrows(IllegalStateException.class, () -> estimator.estimate(Vo2MaxInput.builder().build()));
        assertThrows(IllegalStateException.class, () -> estimator.estimate(Vo2MaxInput.builder()
                .maxHeartRate(202.0).bodyMassKg(69.0).best5MinPowerWatts(370.0).build()));
    }

    @Test
    public void missingMassFailsOnlyWhenFvcOrCogganNeedsTheComparison() {
        assertThrows(IllegalArgumentException.class,
                () -> estimator.estimate(heartOnly().fvcLiters(2.0).build()));
        assertThrows(IllegalArgumentException.class,
                () -> estimator.estimate(heartOnly().best5MinPowerWatts(0.0).build()));
        assertEquals(58.14, estimator.estimate(heartOnly().ftpWatts(0.0).build()).value, 0.0);
    }

    @Test
    public void distinguishesZeroAndNullFtpFraction() {
        Vo2MaxInput.Builder input = heartOnly().bodyMassKg(70.0).ftpFraction(0.0);
        assertEquals(58.14, estimator.estimate(input.ftpWatts(0.0).build()).value, 0.0);
        assertThrows(ArithmeticException.class, () -> estimator.estimate(input.ftpWatts(200.0).build()));
        assertThrows(IllegalArgumentException.class, () -> estimator.estimate(input.ftpFraction(null).build()));
        assertThrows(IllegalArgumentException.class, () -> estimator.estimate(input.ftpWatts(null).build()));
    }

    @Test
    public void nonFiniteInputsKeepPythonComparisonBehavior() {
        Vo2MaxResult nan = estimator.estimate(heartOnly().ftpWatts(250.0)
                .bodyMassKg(70.0).fvcLiters(Double.NaN).build());
        assertTrue(Double.isNaN(nan.value));
        assertEquals(57.75187969924812, nan.confidenceLower, 0.0);
        assertEquals(58.14, nan.confidenceUpper, 0.0);
        Vo2MaxResult infinite = estimator.estimate(heartOnly()
                .ftpWatts(Double.POSITIVE_INFINITY).bodyMassKg(70.0).build());
        assertEquals(Double.POSITIVE_INFINITY, infinite.value, 0.0);
    }

    @Test
    public void originalConstructorStillWorks() {
        Vo2MaxResult result = estimator.estimate(new Vo2MaxInput(70, 300, 300, 200, 50));
        assertEquals(65.8078007518797, result.value, 0.0);
    }
}
