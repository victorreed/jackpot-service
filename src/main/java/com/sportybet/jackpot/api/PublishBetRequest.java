package com.sportybet.jackpot.api;

import com.sportybet.jackpot.domain.Bet;
import com.sportybet.jackpot.domain.Money;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public class PublishBetRequest {
    @NotBlank
    private String betId;

    @NotBlank
    private String userId;

    @NotBlank
    private String jackpotId;

    @NotNull
    @Positive
    private BigDecimal betAmount;

    public Bet toDomain() {
        return new Bet(betId, userId, jackpotId, Money.round(betAmount));
    }

    public String getBetId() { return betId; }
    public void setBetId(String betId) { this.betId = betId; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getJackpotId() { return jackpotId; }
    public void setJackpotId(String jackpotId) { this.jackpotId = jackpotId; }

    public BigDecimal getBetAmount() { return betAmount; }
    public void setBetAmount(BigDecimal betAmount) { this.betAmount = betAmount; }
}
