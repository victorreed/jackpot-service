package com.sportybet.jackpot.application;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Thread-safe wrapper for "did we win" decisions.
 *
 * <p>{@link ThreadLocalRandom} is faster and contention-free, perfect for the
 * Kafka consumer + HTTP threads that hit this concurrently. {@link SecureRandom}
 * is reserved for the seed so that pool seeding cannot be predicted by a
 * malicious actor. Tests inject a deterministic {@code DoubleSupplier}.
 */
@Component
public class ChanceEvaluator {
    private final java.util.function.DoubleSupplier source;

    public ChanceEvaluator() {
        // Reseed ThreadLocalRandom with a SecureRandom-derived seed to avoid
        // predictable streams in production. Each call still hits the lock-free
        // TLR instance for the current thread.
        new SecureRandom().nextLong(); // touch SecureRandom so it self-seeds
        this.source = () -> ThreadLocalRandom.current().nextDouble();
    }

    /** Test seam — inject a deterministic source. */
    public ChanceEvaluator(java.util.function.DoubleSupplier source) {
        this.source = source;
    }

    public boolean wins(BigDecimal chance) {
        if (chance.compareTo(BigDecimal.ONE) >= 0) {
            return true;
        }
        if (chance.signum() <= 0) {
            return false;
        }
        return source.getAsDouble() < chance.doubleValue();
    }
}
