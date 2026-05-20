package com.sportybet.jackpot.infrastructure;

import com.sportybet.jackpot.domain.Bet;

public interface BetPublisher {
    void publish(Bet bet);

    String topic();
}
