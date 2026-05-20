package com.sportybet.jackpot.infrastructure;

import com.sportybet.jackpot.domain.JackpotContribution;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Supplier;

@Repository
public class InMemoryContributionRepository implements ContributionRepository {
    private final ConcurrentMap<String, JackpotContribution> contributions = new ConcurrentHashMap<>();

    @Override
    public JackpotContribution computeIfAbsent(String betId, Supplier<JackpotContribution> creator) {
        return contributions.computeIfAbsent(betId, k -> creator.get());
    }

    @Override
    public Optional<JackpotContribution> findByBetId(String betId) {
        return Optional.ofNullable(contributions.get(betId));
    }

    @Override
    public List<JackpotContribution> findAll() {
        return new ArrayList<>(contributions.values());
    }
}
