package com.sportybet.jackpot.application;

public class ContributionNotFoundException extends RuntimeException {
    public ContributionNotFoundException(String betId) {
        super("No jackpot contribution found for betId: " + betId);
    }
}
