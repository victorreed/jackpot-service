package com.sportybet.jackpot.domain;

/**
 * Thrown when a compare-and-set on a {@link Jackpot} fails because another
 * writer mutated the aggregate concurrently. Callers should refetch and retry.
 */
public class OptimisticLockException extends RuntimeException {
    public OptimisticLockException(String jackpotId, long expectedVersion, long actualVersion) {
        super("Stale jackpot " + jackpotId
                + " (expected version " + expectedVersion + " but found " + actualVersion + ")");
    }
}
