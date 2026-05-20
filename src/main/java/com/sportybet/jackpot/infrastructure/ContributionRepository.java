package com.sportybet.jackpot.infrastructure;

import com.sportybet.jackpot.domain.JackpotContribution;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

public interface ContributionRepository {

    /**
     * Atomic compute-if-absent on {@code betId}. The supplier runs only if no
     * contribution exists for the bet, holding a per-key lock that excludes
     * concurrent callers for the same bet. This is the linchpin of the
     * at-least-once Kafka guarantee: a redelivered bet (potentially observed
     * by two consumer threads in parallel during rebalance) does not
     * double-credit the jackpot pool — only one supplier execution wins.
     *
     * <p>The supplier MUST be the place that mutates the jackpot pool, so the
     * pool credit and the contribution insert are tied together.
     */
    JackpotContribution computeIfAbsent(String betId, Supplier<JackpotContribution> creator);

    Optional<JackpotContribution> findByBetId(String betId);

    List<JackpotContribution> findAll();
}
