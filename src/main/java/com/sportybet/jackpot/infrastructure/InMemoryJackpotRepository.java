package com.sportybet.jackpot.infrastructure;

import com.sportybet.jackpot.domain.Jackpot;
import com.sportybet.jackpot.domain.OptimisticLockException;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Lock-free in-memory store using a {@link ConcurrentHashMap}.
 *
 * <p>{@link #update(Jackpot, long)} uses {@code computeIfPresent} which holds
 * the per-key bin lock for the duration of the remapping function, giving us
 * an atomic compare-and-set keyed by version. This is the same semantics a
 * JPA store would implement with {@code @Version}.
 */
@Repository
public class InMemoryJackpotRepository implements JackpotRepository {
    private final ConcurrentMap<String, Jackpot> jackpots = new ConcurrentHashMap<>();

    @Override
    public Jackpot create(Jackpot jackpot) {
        Jackpot previous = jackpots.putIfAbsent(jackpot.jackpotId(), jackpot);
        if (previous != null) {
            throw new IllegalStateException("Jackpot already exists: " + jackpot.jackpotId());
        }
        return jackpot;
    }

    @Override
    public Optional<Jackpot> findById(String jackpotId) {
        return Optional.ofNullable(jackpots.get(jackpotId));
    }

    @Override
    public List<Jackpot> findAll() {
        return new ArrayList<>(jackpots.values());
    }

    @Override
    public Jackpot update(Jackpot updated, long expectedVersion) {
        Jackpot result = jackpots.computeIfPresent(updated.jackpotId(), (id, current) -> {
            if (current.version() != expectedVersion) {
                throw new OptimisticLockException(id, expectedVersion, current.version());
            }
            return updated;
        });
        if (result == null) {
            throw new IllegalStateException("Cannot update unknown jackpot: " + updated.jackpotId());
        }
        return result;
    }
}
