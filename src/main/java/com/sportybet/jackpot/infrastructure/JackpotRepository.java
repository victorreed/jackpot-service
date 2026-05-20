package com.sportybet.jackpot.infrastructure;

import com.sportybet.jackpot.domain.Jackpot;
import com.sportybet.jackpot.domain.OptimisticLockException;

import java.util.List;
import java.util.Optional;

/**
 * Persistence boundary for the {@link Jackpot} aggregate.
 *
 * <p>The in-memory implementation is intentional per the assignment, but the
 * contract is shaped so a JPA / DynamoDB / Redis implementation could drop in
 * with optimistic concurrency control preserved.
 */
public interface JackpotRepository {

    /** Inserts a new jackpot. Fails if one already exists with the same id. */
    Jackpot create(Jackpot jackpot);

    Optional<Jackpot> findById(String jackpotId);

    List<Jackpot> findAll();

    /**
     * Compare-and-set update keyed on {@code version}.
     *
     * @throws OptimisticLockException if the persisted version no longer
     *         matches the {@code expectedVersion}.
     */
    Jackpot update(Jackpot updated, long expectedVersion);
}
