package com.sportybet.jackpot.infrastructure;

import com.sportybet.jackpot.domain.JackpotReward;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Repository
public class InMemoryRewardRepository implements RewardRepository {
    private final ConcurrentMap<String, JackpotReward> byBetId = new ConcurrentHashMap<>();

    @Override
    public JackpotReward saveIfAbsent(JackpotReward reward) {
        JackpotReward existing = byBetId.putIfAbsent(reward.betId(), reward);
        return existing != null ? existing : reward;
    }

    @Override
    public Optional<JackpotReward> findByBetId(String betId) {
        return Optional.ofNullable(byBetId.get(betId));
    }

    @Override
    public List<JackpotReward> findAll() {
        return new ArrayList<>(byBetId.values());
    }
}
