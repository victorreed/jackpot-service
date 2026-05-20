package com.sportybet.jackpot.infrastructure;

import com.sportybet.jackpot.domain.JackpotReward;

import java.util.List;
import java.util.Optional;

public interface RewardRepository {
    /**
     * Idempotent on {@code betId} — re-evaluating an already-won bet should not
     * double-award. Returns the persisted reward (new or pre-existing).
     */
    JackpotReward saveIfAbsent(JackpotReward reward);

    Optional<JackpotReward> findByBetId(String betId);

    List<JackpotReward> findAll();
}
