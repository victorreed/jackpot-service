package com.sportybet.jackpot.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Probability scales from {@code minimumRewardChance} at the initial pool up
 * to 1.0 once the pool reaches {@code rewardLimit}. The closer the pool is to
 * the cap, the more likely a contributing bet wins.
 */
public final class VariableRewardPolicy implements RewardPolicy {
    @Override
    public BigDecimal chance(Jackpot jackpot) {
        if (jackpot.currentPool().compareTo(jackpot.rewardLimit()) >= 0) {
            return BigDecimal.ONE;
        }

        BigDecimal progress = Money.progressBetween(
                jackpot.initialPool(), jackpot.currentPool(), jackpot.rewardLimit());
        return jackpot.minimumRewardChance()
                .add(BigDecimal.ONE.subtract(jackpot.minimumRewardChance()).multiply(progress))
                .setScale(4, RoundingMode.HALF_UP);
    }
}
