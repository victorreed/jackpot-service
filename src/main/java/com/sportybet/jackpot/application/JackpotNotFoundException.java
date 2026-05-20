package com.sportybet.jackpot.application;

public class JackpotNotFoundException extends RuntimeException {
    public JackpotNotFoundException(String jackpotId) {
        super("No jackpot found for jackpotId: " + jackpotId);
    }
}
