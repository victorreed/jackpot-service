package com.sportybet.jackpot.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class VariableRewardPolicyTest {

    private Jackpot jackpotWithPool(BigDecimal pool) {
        return Jackpot.newJackpot(
                "v1",
                new BigDecimal("1000.00"),
                new BigDecimal("2000.00"),
                ContributionType.FIXED_PERCENTAGE,
                new BigDecimal("0.01"),
                null, null,
                RewardType.VARIABLE_CHANCE,
                null,
                new BigDecimal("0.10")
        ).withCurrentPool(pool);
    }

    @Test
    void guaranteedWinWhenPoolAtLimit() {
        assertThat(new VariableRewardPolicy().chance(jackpotWithPool(new BigDecimal("2000.00"))))
                .isEqualByComparingTo("1");
    }

    @Test
    void minimumChanceWhenPoolIsAtSeed() {
        assertThat(new VariableRewardPolicy().chance(jackpotWithPool(new BigDecimal("1000.00"))))
                .isEqualByComparingTo("0.1000");
    }

    @Test
    void scalesLinearlyBetweenMinimumAndOne() {
        // pool = 1500 -> progress 0.5 -> chance = 0.10 + 0.90*0.5 = 0.55
        assertThat(new VariableRewardPolicy().chance(jackpotWithPool(new BigDecimal("1500.00"))))
                .isEqualByComparingTo("0.5500");
    }
}
