package com.sportybet.jackpot.domain;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Aggregate root for a jackpot configuration plus its mutable pool balance.
 *
 * <p>The aggregate is modelled as an immutable record. Pool mutations produce a
 * <em>new</em> instance with an incremented {@link #version} so that
 * {@code JackpotRepository#update} can implement optimistic concurrency control
 * via compare-and-set. This lets the service safely interleave Kafka-driven
 * contributions and synchronous reward evaluations without a global lock.
 */
public record Jackpot(
        String jackpotId,
        BigDecimal initialPool,
        BigDecimal currentPool,
        BigDecimal rewardLimit,
        ContributionType contributionType,
        BigDecimal contributionPercentage,
        BigDecimal maxContributionPercentage,
        BigDecimal minContributionPercentage,
        RewardType rewardType,
        BigDecimal rewardChance,
        BigDecimal minimumRewardChance,
        long version
) {
    public Jackpot {
        Objects.requireNonNull(jackpotId, "jackpotId");
        Objects.requireNonNull(initialPool, "initialPool");
        Objects.requireNonNull(currentPool, "currentPool");
        Objects.requireNonNull(contributionType, "contributionType");
        Objects.requireNonNull(rewardType, "rewardType");
    }

    /** Convenience constructor for a freshly created jackpot at version 0. */
    public static Jackpot newJackpot(
            String jackpotId,
            BigDecimal initialPool,
            BigDecimal rewardLimit,
            ContributionType contributionType,
            BigDecimal contributionPercentage,
            BigDecimal maxContributionPercentage,
            BigDecimal minContributionPercentage,
            RewardType rewardType,
            BigDecimal rewardChance,
            BigDecimal minimumRewardChance
    ) {
        return new Jackpot(
                jackpotId,
                initialPool,
                initialPool,
                rewardLimit,
                contributionType,
                contributionPercentage,
                maxContributionPercentage,
                minContributionPercentage,
                rewardType,
                rewardChance,
                minimumRewardChance,
                0L
        );
    }

    public Jackpot withCurrentPool(BigDecimal newPool) {
        return new Jackpot(
                jackpotId, initialPool, newPool, rewardLimit,
                contributionType, contributionPercentage,
                maxContributionPercentage, minContributionPercentage,
                rewardType, rewardChance, minimumRewardChance,
                version + 1
        );
    }

    /** Resets the pool to the initial seed (used after a reward is awarded). */
    public Jackpot withPoolReset() {
        return withCurrentPool(initialPool);
    }
}
