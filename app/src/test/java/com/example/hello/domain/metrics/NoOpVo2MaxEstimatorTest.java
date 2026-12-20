package com.example.hello.domain.metrics;

import org.junit.Test;

public class NoOpVo2MaxEstimatorTest {
    @Test(expected = UnsupportedOperationException.class)
    public void placeholderDoesNotProduceAnEstimate() {
        Vo2MaxEstimator estimator = new NoOpVo2MaxEstimator();
        estimator.estimate(new Vo2MaxInput(70, 300, 285, null, null));
    }
}
