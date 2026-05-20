package com.sportybet.jackpot.domain;

import java.math.BigDecimal;

/**
 * Strategy for computing how much of a bet's stake feeds the jackpot pool.
 * Sealed so that new contribution types must be registered explicitly in
 * {@link PolicyFactory} and the compiler can enforce exhaustive handling.
 */
public sealed interface ContributionPolicy
        permits FixedContributionPolicy, VariableContributionPolicy {
    BigDecimal calculate(Jackpot jackpot, BigDecimal stakeAmount);
}
