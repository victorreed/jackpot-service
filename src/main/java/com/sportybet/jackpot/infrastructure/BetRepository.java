package com.sportybet.jackpot.infrastructure;

import com.sportybet.jackpot.domain.Bet;

import java.util.List;
import java.util.Optional;

public interface BetRepository {
    Bet saveIfAbsent(Bet bet);

    Optional<Bet> findByBetId(String betId);

    List<Bet> findAll();
}
