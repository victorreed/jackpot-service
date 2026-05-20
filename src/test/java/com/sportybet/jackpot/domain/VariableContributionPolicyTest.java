package com.sportybet.jackpot.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class VariableContributionPolicyTest {

    private Jackpot jackpotWithPool(BigDecimal pool) {
        Jackpot j = Jackpot.newJackpot(
                "v1",
                new BigDecimal("1000.00"),
                new BigDecimal("10000.00"),
                ContributionType.VARIABLE_PERCENTAGE,
                null,
                new BigDecimal("0.10"),
                new BigDecimal("0.01"),
                RewardType.FIXED_CHANCE,
                new BigDecimal("0.05"),
                null
        );
        return j.withCurrentPool(pool);
    }

    @Test
    void maxPercentageWhenPoolIsAtSeed() {
        BigDecimal c = new VariableContributionPolicy()
                .calculate(jackpotWithPool(new BigDecimal("1000.00")), new BigDecimal("100"));
        assertThat(c).isEqualByComparingTo("10.00");
    }

    @Test
    void decreasesLinearlyAsPoolGrows() {
        BigDecimal c = new VariableContributionPolicy()
                .calculate(jackpotWithPool(new BigDecimal("5500.00")), new BigDecimal("100"));
        assertThat(c).isEqualByComparingTo("5.50");
    }

    @Test
    void floorsToMinimumWhenPoolFull() {
        BigDecimal c = new VariableContributionPolicy()
                .calculate(jackpotWithPool(new BigDecimal("10000.00")), new BigDecimal("100"));
        assertThat(c).isEqualByComparingTo("1.00");
    }
}
