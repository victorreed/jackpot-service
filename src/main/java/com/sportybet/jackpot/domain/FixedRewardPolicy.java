package com.sportybet.jackpot.domain;

import java.math.BigDecimal;

public final class FixedRewardPolicy implements RewardPolicy {
    @Override
    public BigDecimal chance(Jackpot jackpot) {
        return jackpot.rewardChance();
    }
}
