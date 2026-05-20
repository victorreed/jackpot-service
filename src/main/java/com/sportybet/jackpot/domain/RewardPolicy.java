package com.sportybet.jackpot.domain;

import java.math.BigDecimal;

/**
 * Strategy that returns the probability (0..1) a given jackpot pays out on a
 * contributing bet. Sealed so new reward modes must be wired in {@link PolicyFactory}.
 */
public sealed interface RewardPolicy
        permits FixedRewardPolicy, VariableRewardPolicy {
    BigDecimal chance(Jackpot jackpot);
}
