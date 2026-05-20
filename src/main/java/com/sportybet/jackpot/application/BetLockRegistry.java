package com.sportybet.jackpot.application;

import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

/**
 * Per-bet striped locking. Acts as a fence around reward evaluation so two
 * concurrent {@code POST /api/rewards/evaluate} calls for the same betId
 * cannot both decide the bet won (or one win and one lose) when the
 * underlying jackpot pool is being mutated in parallel.
 *
 * <p>The lock map is left to grow; for the in-memory assessment this is
 * bounded by the number of unique bets processed. In a production replacement
 * we would either back this with a distributed lock (Redis SETNX, ZK lease)
 * or evict entries via {@link java.lang.ref.WeakReference} or LRU.
 */
@Component
public class BetLockRegistry {
    private final ConcurrentMap<String, ReentrantLock> locks = new ConcurrentHashMap<>();

    public <T> T withLock(String betId, Supplier<T> body) {
        ReentrantLock lock = locks.computeIfAbsent(betId, k -> new ReentrantLock());
        lock.lock();
        try {
            return body.get();
        } finally {
            lock.unlock();
        }
    }
}
