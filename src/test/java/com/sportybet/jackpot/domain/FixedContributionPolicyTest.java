package com.sportybet.jackpot.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class FixedContributionPolicyTest {

    @Test
    void appliesFlatPercentage() {
        Jackpot jackpot = Jackpot.newJackpot(
                "j1",
                new BigDecimal("1000.00"),
                new BigDecimal("10000.00"),
                ContributionType.FIXED_PERCENTAGE,
                new BigDecimal("0.05"),
                null, null,
                RewardType.FIXED_CHANCE,
                new BigDecimal("0.10"),
                null
        );

        BigDecimal contribution = new FixedContributionPolicy().calculate(jackpot, new BigDecimal("200.00"));

        assertThat(contribution).isEqualByComparingTo("10.00");
    }
}
