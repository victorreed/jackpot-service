package com.sportybet.jackpot.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class MoneyTest {

    @Test
    void roundsToTwoDecimalsHalfUp() {
        assertThat(Money.round(new BigDecimal("1.005"))).isEqualByComparingTo("1.01");
        assertThat(Money.round(new BigDecimal("1.004"))).isEqualByComparingTo("1.00");
    }

    @Test
    void ratioClampsToOneWhenCurrentExceedsLimit() {
        assertThat(Money.ratio(new BigDecimal("200"), new BigDecimal("100"))).isEqualByComparingTo("1");
    }

    @Test
    void ratioReturnsOneWhenLimitIsZero() {
        assertThat(Money.ratio(new BigDecimal("10"), BigDecimal.ZERO)).isEqualByComparingTo("1");
    }

    @Test
    void ratioComputesNormalCase() {
        assertThat(Money.ratio(new BigDecimal("25"), new BigDecimal("100")))
                .isEqualByComparingTo("0.25");
    }
}
