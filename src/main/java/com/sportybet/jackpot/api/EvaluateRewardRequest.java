package com.sportybet.jackpot.api;

import jakarta.validation.constraints.NotBlank;

public class EvaluateRewardRequest {
    @NotBlank
    private String betId;

    public String getBetId() { return betId; }
    public void setBetId(String betId) { this.betId = betId; }
}
