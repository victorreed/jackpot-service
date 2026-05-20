package com.sportybet.jackpot.domain;

/**
 * Resolves policies from configuration enums. Switch expressions on sealed
 * enums give the compiler enough information to detect missing branches when
 * new types are added.
 *
 * <p>The policies themselves are stateless; we cache singletons to avoid
 * per-call allocation.
 */
public class PolicyFactory {
    private static final ContributionPolicy FIXED_CONTRIBUTION = new FixedContributionPolicy();
    private static final ContributionPolicy VARIABLE_CONTRIBUTION = new VariableContributionPolicy();
    private static final RewardPolicy FIXED_REWARD = new FixedRewardPolicy();
    private static final RewardPolicy VARIABLE_REWARD = new VariableRewardPolicy();

    public ContributionPolicy contributionPolicyFor(ContributionType type) {
        return switch (type) {
            case FIXED_PERCENTAGE -> FIXED_CONTRIBUTION;
            case VARIABLE_PERCENTAGE -> VARIABLE_CONTRIBUTION;
        };
    }

    public RewardPolicy rewardPolicyFor(RewardType type) {
        return switch (type) {
            case FIXED_CHANCE -> FIXED_REWARD;
            case VARIABLE_CHANCE -> VARIABLE_REWARD;
        };
    }
}
