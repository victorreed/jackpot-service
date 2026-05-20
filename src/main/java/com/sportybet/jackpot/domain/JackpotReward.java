package com.sportybet.jackpot.domain;

import java.math.BigDecimal;
import java.time.Instant;

public record JackpotReward(
        String betId,
        String userId,
        String jackpotId,
        BigDecimal jackpotRewardAmount,
        Instant createdAt
) {
}
