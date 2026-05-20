package com.sportybet.jackpot.domain;

import java.math.BigDecimal;

/**
 * As the pool grows from its initial seed toward {@code rewardLimit}, the
 * percentage diminishes linearly from {@code maxContributionPercentage} down
 * to {@code minContributionPercentage}, ensuring early bets contribute more
 * and later bets contribute less as the pool fills.
 */
public final class VariableContributionPolicy implements ContributionPolicy {
    @Override
    public BigDecimal calculate(Jackpot jackpot, BigDecimal stakeAmount) {
        BigDecimal progress = Money.progressBetween(
                jackpot.initialPool(), jackpot.currentPool(), jackpot.rewardLimit());
        BigDecimal spread = jackpot.maxContributionPercentage().subtract(jackpot.minContributionPercentage());
        BigDecimal percentage = jackpot.maxContributionPercentage().subtract(spread.multiply(progress));

        if (percentage.compareTo(jackpot.minContributionPercentage()) < 0) {
            percentage = jackpot.minContributionPercentage();
        }

        return Money.round(stakeAmount.multiply(percentage));
    }
}
