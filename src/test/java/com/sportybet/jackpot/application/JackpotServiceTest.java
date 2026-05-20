package com.sportybet.jackpot.application;

import com.sportybet.jackpot.domain.Bet;
import com.sportybet.jackpot.domain.ContributionType;
import com.sportybet.jackpot.domain.Jackpot;
import com.sportybet.jackpot.domain.PolicyFactory;
import com.sportybet.jackpot.domain.RewardType;
import com.sportybet.jackpot.infrastructure.InMemoryBetRepository;
import com.sportybet.jackpot.infrastructure.InMemoryContributionRepository;
import com.sportybet.jackpot.infrastructure.InMemoryJackpotRepository;
import com.sportybet.jackpot.infrastructure.InMemoryRewardRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;


class JackpotServiceTest {

    private InMemoryJackpotRepository jackpotRepo;
    private InMemoryBetRepository betRepo;
    private InMemoryContributionRepository contributionRepo;
    private InMemoryRewardRepository rewardRepo;
    private JackpotService service;
    private Deque<Double> randomQueue;

    @BeforeEach
    void setUp() {
        jackpotRepo = new InMemoryJackpotRepository();
        betRepo = new InMemoryBetRepository();
        contributionRepo = new InMemoryContributionRepository();
        rewardRepo = new InMemoryRewardRepository();
        randomQueue = new ArrayDeque<>();
        ChanceEvaluator deterministic = new ChanceEvaluator(() ->
                randomQueue.isEmpty() ? 1.0 : randomQueue.poll());
        service = new JackpotService(
                jackpotRepo, betRepo, contributionRepo, rewardRepo,
                new PolicyFactory(), deterministic,
                new BetLockRegistry(),
                Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC),
                new SimpleMeterRegistry()
        );
    }

    @Test
    void contributionIsIdempotentOnBetId() {
        Jackpot jackpot = jackpotRepo.create(Jackpot.newJackpot(
                "j1", new BigDecimal("1000.00"), new BigDecimal("10000.00"),
                ContributionType.FIXED_PERCENTAGE, new BigDecimal("0.05"), null, null,
                RewardType.FIXED_CHANCE, new BigDecimal("0.01"), null));

        Bet bet = new Bet("bet-1", "u1", "j1", new BigDecimal("100.00"));

        service.contribute(bet);
        service.contribute(bet); // redelivery

        assertThat(contributionRepo.findAll()).hasSize(1);
        assertThat(betRepo.findAll()).hasSize(1);
        Jackpot after = jackpotRepo.findById("j1").orElseThrow();
        assertThat(after.currentPool()).isEqualByComparingTo("1005.00"); // credited once
    }

    @Test
    void rewardReplaysSameOutcomeOnReevaluation() {
        jackpotRepo.create(Jackpot.newJackpot(
                "j1", new BigDecimal("1000.00"), new BigDecimal("10000.00"),
                ContributionType.FIXED_PERCENTAGE, new BigDecimal("0.05"), null, null,
                RewardType.FIXED_CHANCE, new BigDecimal("0.50"), null));
        service.contribute(new Bet("bet-1", "u1", "j1", new BigDecimal("100.00")));

        randomQueue.offer(0.1); // wins (0.1 < 0.5)
        RewardEvaluation first = service.evaluateReward("bet-1");
        assertThat(first.won()).isTrue();
        BigDecimal pool = jackpotRepo.findById("j1").orElseThrow().currentPool();
        assertThat(pool).isEqualByComparingTo("1000.00"); // reset to initial

        randomQueue.offer(0.99); // would lose, but cached outcome should win
        RewardEvaluation second = service.evaluateReward("bet-1");
        assertThat(second.won()).isTrue();
        assertThat(rewardRepo.findAll()).hasSize(1);
    }

    @Test
    void evaluatingUnknownBetThrowsContributionNotFound() {
        assertThatThrownBy(() -> service.evaluateReward("nope"))
                .isInstanceOf(ContributionNotFoundException.class);
    }

    @Test
    void concurrentContributionsAllLandExactlyOnce() throws InterruptedException {
        jackpotRepo.create(Jackpot.newJackpot(
                "j1", new BigDecimal("1000.00"), new BigDecimal("100000.00"),
                ContributionType.FIXED_PERCENTAGE, new BigDecimal("0.10"), null, null,
                RewardType.FIXED_CHANCE, new BigDecimal("0.0"), null));

        int threads = 16;
        int betsPerThread = 25;
        int total = threads * betsPerThread;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch latch = new CountDownLatch(total);

        for (int t = 0; t < threads; t++) {
            final int threadId = t;
            pool.submit(() -> {
                for (int i = 0; i < betsPerThread; i++) {
                    String betId = "bet-" + threadId + "-" + i;
                    service.contribute(new Bet(betId, "u" + threadId, "j1", new BigDecimal("100.00")));
                    latch.countDown();
                }
            });
        }
        latch.await(10, TimeUnit.SECONDS);
        pool.shutdown();

        assertThat(contributionRepo.findAll()).hasSize(total);
        // Each bet credits 10.00. Total = total * 10.00 + initial 1000.00.
        BigDecimal expected = new BigDecimal(total).multiply(new BigDecimal("10.00"))
                .add(new BigDecimal("1000.00"));
        assertThat(jackpotRepo.findById("j1").orElseThrow().currentPool())
                .isEqualByComparingTo(expected);
    }
}
