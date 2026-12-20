package com.example.hello.domain.metrics;

/** 等待用户提供 .py 公式后迁移 */
public final class NoOpVo2MaxEstimator implements Vo2MaxEstimator {
    @Override
    public Vo2MaxResult estimate(Vo2MaxInput input) {
        throw new UnsupportedOperationException("等待用户提供 .py 公式后迁移");
    }
}
