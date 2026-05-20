package com.sportybet.jackpot.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class Money {
    private Money() {
    }

    public static BigDecimal round(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal ratio(BigDecimal current, BigDecimal limit) {
        if (limit.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ONE;
        }

        BigDecimal ratio = current.divide(limit, 6, RoundingMode.HALF_UP);
        return clampProbability(ratio);
    }

    public static BigDecimal progressBetween(BigDecimal start, BigDecimal current, BigDecimal limit) {
        BigDecimal span = limit.subtract(start);
        if (span.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ONE;
        }

        BigDecimal progress = current.subtract(start).divide(span, 6, RoundingMode.HALF_UP);
        return clampProbability(progress);
    }

    private static BigDecimal clampProbability(BigDecimal ratio) {
        if (ratio.compareTo(BigDecimal.ONE) > 0) {
            return BigDecimal.ONE;
        }
        if (ratio.compareTo(BigDecimal.ZERO) < 0) {
            return BigDecimal.ZERO;
        }
        return ratio;
    }
}
