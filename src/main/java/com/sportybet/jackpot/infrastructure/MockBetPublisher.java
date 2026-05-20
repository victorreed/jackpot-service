package com.sportybet.jackpot.infrastructure;

import com.sportybet.jackpot.application.JackpotService;
import com.sportybet.jackpot.domain.Bet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * No-Docker fallback allowed by the assignment: log the Kafka payload and run
 * the same consumer-side contribution flow in-process.
 */
@Component
@Profile("mock-kafka")
public class MockBetPublisher implements BetPublisher {
    private static final Logger log = LoggerFactory.getLogger(MockBetPublisher.class);

    private final JackpotService jackpotService;
    private final String betsTopic;

    public MockBetPublisher(
            JackpotService jackpotService,
            @Value("${jackpot.kafka.bets-topic}") String betsTopic
    ) {
        this.jackpotService = jackpotService;
        this.betsTopic = betsTopic;
    }

    @Override
    public void publish(Bet bet) {
        log.info("Mock Kafka publish to {}: {}", betsTopic, bet);
        jackpotService.contribute(bet);
    }

    @Override
    public String topic() {
        return betsTopic + " (mock)";
    }
}
