package com.sportybet.jackpot.api;

import com.sportybet.jackpot.domain.ContributionType;
import com.sportybet.jackpot.domain.Jackpot;
import com.sportybet.jackpot.domain.Money;
import com.sportybet.jackpot.domain.RewardType;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public class CreateJackpotRequest {
    @NotBlank
    private String jackpotId;

    @NotNull
    @Positive
    private BigDecimal initialPool;

    @Positive
    private BigDecimal rewardLimit;

    @NotNull
    private ContributionType contributionType;

    @DecimalMin("0.0")
    @DecimalMax("1.0")
    private BigDecimal contributionPercentage;

    @DecimalMin("0.0")
    @DecimalMax("1.0")
    private BigDecimal maxContributionPercentage;

    @DecimalMin("0.0")
    @DecimalMax("1.0")
    private BigDecimal minContributionPercentage;

    @NotNull
    private RewardType rewardType;

    @DecimalMin("0.0")
    @DecimalMax("1.0")
    private BigDecimal rewardChance;

    @DecimalMin("0.0")
    @DecimalMax("1.0")
    private BigDecimal minimumRewardChance;

    public Jackpot toDomain() {
        validatePolicyFields();
        BigDecimal resolvedRewardLimit = rewardLimit == null ? initialPool.multiply(BigDecimal.TEN) : rewardLimit;
        return Jackpot.newJackpot(
                jackpotId,
                Money.round(initialPool),
                Money.round(resolvedRewardLimit),
                contributionType,
                contributionPercentage,
                maxContributionPercentage,
                minContributionPercentage == null ? new BigDecimal("0.01") : minContributionPercentage,
                rewardType,
                rewardChance,
                minimumRewardChance
        );
    }

    private void validatePolicyFields() {
        if (contributionType == ContributionType.FIXED_PERCENTAGE && contributionPercentage == null) {
            throw new IllegalArgumentException("contributionPercentage is required for FIXED_PERCENTAGE jackpots");
        }
        if (contributionType == ContributionType.VARIABLE_PERCENTAGE && maxContributionPercentage == null) {
            throw new IllegalArgumentException("maxContributionPercentage is required for VARIABLE_PERCENTAGE jackpots");
        }
        if (rewardType == RewardType.FIXED_CHANCE && rewardChance == null) {
            throw new IllegalArgumentException("rewardChance is required for FIXED_CHANCE jackpots");
        }
        if (rewardType == RewardType.VARIABLE_CHANCE && minimumRewardChance == null) {
            throw new IllegalArgumentException("minimumRewardChance is required for VARIABLE_CHANCE jackpots");
        }
    }

    public String getJackpotId() { return jackpotId; }
    public void setJackpotId(String jackpotId) { this.jackpotId = jackpotId; }

    public BigDecimal getInitialPool() { return initialPool; }
    public void setInitialPool(BigDecimal initialPool) { this.initialPool = initialPool; }

    public BigDecimal getRewardLimit() { return rewardLimit; }
    public void setRewardLimit(BigDecimal rewardLimit) { this.rewardLimit = rewardLimit; }

    public ContributionType getContributionType() { return contributionType; }
    public void setContributionType(ContributionType contributionType) { this.contributionType = contributionType; }

    public BigDecimal getContributionPercentage() { return contributionPercentage; }
    public void setContributionPercentage(BigDecimal contributionPercentage) { this.contributionPercentage = contributionPercentage; }

    public BigDecimal getMaxContributionPercentage() { return maxContributionPercentage; }
    public void setMaxContributionPercentage(BigDecimal maxContributionPercentage) { this.maxContributionPercentage = maxContributionPercentage; }

    public BigDecimal getMinContributionPercentage() { return minContributionPercentage; }
    public void setMinContributionPercentage(BigDecimal minContributionPercentage) { this.minContributionPercentage = minContributionPercentage; }

    public RewardType getRewardType() { return rewardType; }
    public void setRewardType(RewardType rewardType) { this.rewardType = rewardType; }

    public BigDecimal getRewardChance() { return rewardChance; }
    public void setRewardChance(BigDecimal rewardChance) { this.rewardChance = rewardChance; }

    public BigDecimal getMinimumRewardChance() { return minimumRewardChance; }
    public void setMinimumRewardChance(BigDecimal minimumRewardChance) { this.minimumRewardChance = minimumRewardChance; }
}
