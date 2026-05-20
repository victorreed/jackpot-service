package com.sportybet.jackpot.infrastructure;

import com.sportybet.jackpot.domain.Bet;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Repository
public class InMemoryBetRepository implements BetRepository {
    private final ConcurrentMap<String, Bet> byBetId = new ConcurrentHashMap<>();

    @Override
    public Bet saveIfAbsent(Bet bet) {
        Bet existing = byBetId.putIfAbsent(bet.betId(), bet);
        return existing != null ? existing : bet;
    }

    @Override
    public Optional<Bet> findByBetId(String betId) {
        return Optional.ofNullable(byBetId.get(betId));
    }

    @Override
    public List<Bet> findAll() {
        return new ArrayList<>(byBetId.values());
    }
}
