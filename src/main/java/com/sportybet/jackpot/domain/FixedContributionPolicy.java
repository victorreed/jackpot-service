package com.sportybet.jackpot.domain;

import java.math.BigDecimal;

public final class FixedContributionPolicy implements ContributionPolicy {
    @Override
    public BigDecimal calculate(Jackpot jackpot, BigDecimal stakeAmount) {
        return Money.round(stakeAmount.multiply(jackpot.contributionPercentage()));
    }
}
