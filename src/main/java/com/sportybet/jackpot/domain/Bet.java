package com.sportybet.jackpot.domain;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Immutable bet event. Transported over Kafka, so Jackson must be able to
 * deserialize it; record components carry the JSON property names by default.
 */
public record Bet(String betId, String userId, String jackpotId, BigDecimal betAmount) {
    public Bet {
        Objects.requireNonNull(betId, "betId");
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(jackpotId, "jackpotId");
        Objects.requireNonNull(betAmount, "betAmount");
        if (betAmount.signum() <= 0) {
            throw new IllegalArgumentException("betAmount must be positive");
        }
    }
}
