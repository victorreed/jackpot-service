package com.sportybet.jackpot.application;

import com.sportybet.jackpot.domain.JackpotReward;

import java.math.BigDecimal;

public record RewardEvaluation(
        String betId,
        String jackpotId,
        boolean won,
        BigDecimal chance,
        JackpotReward reward
) {
}
