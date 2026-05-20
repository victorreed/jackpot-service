package com.sportybet.jackpot.domain;

import java.math.BigDecimal;
import java.time.Instant;

public record JackpotContribution(
        String betId,
        String userId,
        String jackpotId,
        BigDecimal stakeAmount,
        BigDecimal contributionAmount,
        BigDecimal currentJackpotAmount,
        Instant createdAt
) {
}
