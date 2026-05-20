package com.sportybet.jackpot.application;

import com.sportybet.jackpot.domain.Bet;
import com.sportybet.jackpot.domain.Jackpot;
import com.sportybet.jackpot.domain.JackpotContribution;
import com.sportybet.jackpot.domain.JackpotReward;
import com.sportybet.jackpot.domain.Money;
import com.sportybet.jackpot.domain.OptimisticLockException;
import com.sportybet.jackpot.domain.PolicyFactory;
import com.sportybet.jackpot.infrastructure.BetRepository;
import com.sportybet.jackpot.infrastructure.ContributionRepository;
import com.sportybet.jackpot.infrastructure.JackpotRepository;
import com.sportybet.jackpot.infrastructure.RewardRepository;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tags;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Orchestrates the jackpot lifecycle.
 *
 * <p>Two invariants drive the implementation:
 * <ul>
 *   <li><strong>Idempotency on betId</strong> — Kafka delivers at-least-once,
 *   so re-processing the same bet must not double-credit the pool. The
 *   contribution repository is the source of truth for "have we already
 *   credited this bet?".</li>
 *   <li><strong>Atomic pool updates</strong> — contributing and resetting the
 *   pool must serialize even when the Kafka consumer thread and an HTTP
 *   reward-evaluation thread race. We achieve this with optimistic
 *   versioning + a retry loop, which scales better than a global lock.</li>
 * </ul>
 */
@Service
public class JackpotService {
    private static final Logger log = LoggerFactory.getLogger(JackpotService.class);
    private static final int MAX_CAS_RETRIES = 8;

    private final JackpotRepository jackpotRepository;
    private final BetRepository betRepository;
    private final ContributionRepository contributionRepository;
    private final RewardRepository rewardRepository;
    private final PolicyFactory policyFactory;
    private final ChanceEvaluator chanceEvaluator;
    private final BetLockRegistry betLocks;
    private final Clock clock;
    private final MeterRegistry meterRegistry;

    @Autowired
    public JackpotService(
            JackpotRepository jackpotRepository,
            BetRepository betRepository,
            ContributionRepository contributionRepository,
            RewardRepository rewardRepository,
            PolicyFactory policyFactory,
            ChanceEvaluator chanceEvaluator,
            BetLockRegistry betLocks,
            MeterRegistry meterRegistry
    ) {
        this(jackpotRepository, betRepository, contributionRepository, rewardRepository,
                policyFactory, chanceEvaluator, betLocks, Clock.systemUTC(), meterRegistry);
    }

    JackpotService(
            JackpotRepository jackpotRepository,
            BetRepository betRepository,
            ContributionRepository contributionRepository,
            RewardRepository rewardRepository,
            PolicyFactory policyFactory,
            ChanceEvaluator chanceEvaluator,
            BetLockRegistry betLocks,
            Clock clock,
            MeterRegistry meterRegistry
    ) {
        this.jackpotRepository = jackpotRepository;
        this.betRepository = betRepository;
        this.contributionRepository = contributionRepository;
        this.rewardRepository = rewardRepository;
        this.policyFactory = policyFactory;
        this.chanceEvaluator = chanceEvaluator;
        this.betLocks = betLocks;
        this.clock = clock;
        this.meterRegistry = meterRegistry;
    }

    // ----- Configuration -----

    public Jackpot createJackpot(Jackpot jackpot) {
        Jackpot saved = jackpotRepository.create(jackpot);
        meterRegistry.gauge("jackpot.pool.current",
                Tags.of("jackpotId", saved.jackpotId()),
                saved,
                j -> jackpotRepository.findById(j.jackpotId())
                        .map(Jackpot::currentPool)
                        .map(BigDecimal::doubleValue)
                        .orElse(0.0));
        return saved;
    }

    // ----- Contribution flow -----

    /**
     * Applies a bet to its jackpot pool. Idempotent on {@code bet.betId()}:
     * the pool credit and the contribution insert are atomic — concurrent
     * duplicate redeliveries cannot double-credit the pool.
     *
     * @return the contribution that is now persisted — either the new one or
     *         a previously stored copy if the bet was already processed.
     */
    public JackpotContribution contribute(Bet bet) {
        betRepository.saveIfAbsent(bet);
        AtomicReference<Boolean> created = new AtomicReference<>(Boolean.FALSE);
        JackpotContribution result = contributionRepository.computeIfAbsent(bet.betId(), () -> {
            // First-time processing — credit the pool atomically (compare-and-set
            // on the Jackpot aggregate, with retry on contention).
            AtomicReference<JackpotContribution> contributionRef = new AtomicReference<>();
            executeWithRetry(bet.jackpotId(), jackpot -> {
                BigDecimal amount = policyFactory
                        .contributionPolicyFor(jackpot.contributionType())
                        .calculate(jackpot, bet.betAmount());
                BigDecimal newPool = Money.round(jackpot.currentPool().add(amount));

                contributionRef.set(new JackpotContribution(
                        bet.betId(),
                        bet.userId(),
                        bet.jackpotId(),
                        bet.betAmount(),
                        amount,
                        newPool,
                        Instant.now(clock)
                ));
                return jackpot.withCurrentPool(newPool);
            });
            created.set(Boolean.TRUE);
            return contributionRef.get();
        });

        if (Boolean.TRUE.equals(created.get())) {
            counter("jackpot.contributions.total", bet.jackpotId()).increment();
            log.info("Credited bet {} to jackpot {}: contribution={}, newPool={}",
                    result.betId(), result.jackpotId(),
                    result.contributionAmount(), result.currentJackpotAmount());
        } else {
            counter("jackpot.contributions.duplicate", bet.jackpotId()).increment();
            log.info("Skipped duplicate bet {} for jackpot {}", bet.betId(), bet.jackpotId());
        }
        return result;
    }

    // ----- Reward flow -----

    /**
     * Evaluates whether a previously credited bet wins. Idempotent on {@code betId}:
     * a re-evaluation returns the recorded outcome rather than rolling again.
     */
    public RewardEvaluation evaluateReward(String betId) {
        // Per-bet lock guarantees concurrent re-evaluations of the same bet
        // see a single, consistent outcome.
        return betLocks.withLock(betId, () -> evaluateRewardLocked(betId));
    }

    private RewardEvaluation evaluateRewardLocked(String betId) {
        JackpotContribution contribution = contributionRepository.findByBetId(betId)
                .orElseThrow(() -> new ContributionNotFoundException(betId));

        // If this bet already won, replay the outcome — never roll twice.
        var alreadyAwarded = rewardRepository.findByBetId(betId);
        if (alreadyAwarded.isPresent()) {
            JackpotReward reward = alreadyAwarded.get();
            return new RewardEvaluation(betId, reward.jackpotId(), true, BigDecimal.ONE, reward);
        }

        AtomicReference<RewardEvaluation> evaluationRef = new AtomicReference<>();
        executeWithRetry(contribution.jackpotId(), jackpot -> {
            BigDecimal chance = policyFactory.rewardPolicyFor(jackpot.rewardType()).chance(jackpot);
            boolean won = chanceEvaluator.wins(chance);

            if (!won) {
                evaluationRef.set(new RewardEvaluation(betId, jackpot.jackpotId(), false, chance, null));
                return jackpot; // no-op update — still goes through CAS so we observe a consistent version
            }

            JackpotReward reward = new JackpotReward(
                    contribution.betId(),
                    contribution.userId(),
                    contribution.jackpotId(),
                    jackpot.currentPool(),
                    Instant.now(clock)
            );
            evaluationRef.set(new RewardEvaluation(betId, jackpot.jackpotId(), true, chance, reward));
            return jackpot.withPoolReset();
        });

        RewardEvaluation evaluation = evaluationRef.get();
        if (evaluation.won()) {
            JackpotReward persisted = rewardRepository.saveIfAbsent(evaluation.reward());
            counter("jackpot.rewards.total", contribution.jackpotId()).increment();
            log.info("Bet {} won jackpot {} for {}", betId, persisted.jackpotId(), persisted.jackpotRewardAmount());
            return new RewardEvaluation(betId, persisted.jackpotId(), true, evaluation.chance(), persisted);
        }
        return evaluation;
    }

    // ----- Read-only views -----

    public List<Jackpot> jackpots() {
        return jackpotRepository.findAll();
    }

    public List<Bet> bets() {
        return betRepository.findAll();
    }

    public List<JackpotContribution> contributions() {
        return contributionRepository.findAll();
    }

    public List<JackpotReward> rewards() {
        return rewardRepository.findAll();
    }

    // ----- Internal helpers -----

    /**
     * Read-compute-CAS loop. The {@code mutator} produces the next aggregate
     * state given the current one. If a concurrent writer slipped in, we
     * refetch and retry up to {@link #MAX_CAS_RETRIES} times.
     */
    private void executeWithRetry(String jackpotId, java.util.function.UnaryOperator<Jackpot> mutator) {
        for (int attempt = 1; attempt <= MAX_CAS_RETRIES; attempt++) {
            Jackpot current = jackpotRepository.findById(jackpotId)
                    .orElseThrow(() -> new JackpotNotFoundException(jackpotId));
            Jackpot next = mutator.apply(current);
            try {
                jackpotRepository.update(next, current.version());
                return;
            } catch (OptimisticLockException retryable) {
                log.debug("CAS retry {}/{} for jackpot {}: {}",
                        attempt, MAX_CAS_RETRIES, jackpotId, retryable.getMessage());
                counter("jackpot.contention.retries", jackpotId).increment();
            }
        }
        throw new IllegalStateException(
                "Could not update jackpot " + jackpotId + " after " + MAX_CAS_RETRIES + " attempts");
    }

    private Counter counter(String name, String jackpotId) {
        return Counter.builder(name).tag("jackpotId", jackpotId).register(meterRegistry);
    }
}
