package com.sportybet.jackpot.infrastructure;

import com.sportybet.jackpot.domain.Bet;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;

/**
 * Publishes bets to the Kafka ingestion topic with the bet id used as the
 * partition key (ordering per bet and per user partition affinity).
 *
 * <p>The producer is configured for idempotent + acks=all delivery
 * (see {@link KafkaConfig}). Callers receive a future they can join for
 * end-to-end synchronous semantics if needed.
 */
@Component
@Profile("!mock-kafka")
public class KafkaBetPublisher implements BetPublisher {
    private static final Logger log = LoggerFactory.getLogger(KafkaBetPublisher.class);
    static final String CORRELATION_HEADER = "X-Correlation-Id";

    private final KafkaTemplate<String, Bet> kafkaTemplate;
    private final String betsTopic;

    public KafkaBetPublisher(
            KafkaTemplate<String, Bet> kafkaTemplate,
            @Value("${jackpot.kafka.bets-topic}") String betsTopic
    ) {
        this.kafkaTemplate = kafkaTemplate;
        this.betsTopic = betsTopic;
    }

    @Override
    public void publish(Bet bet) {
        ProducerRecord<String, Bet> record =
                new ProducerRecord<>(betsTopic, null, bet.betId(), bet);

        String correlationId = MDC.get("correlationId");
        if (correlationId != null) {
            record.headers().add(new RecordHeader(
                    CORRELATION_HEADER, correlationId.getBytes(StandardCharsets.UTF_8)));
        }

        CompletableFuture<SendResult<String, Bet>> future = kafkaTemplate.send(record);
        future.whenComplete((result, error) -> {
            if (error != null) {
                log.error("Failed to publish bet {} to {}", bet.betId(), betsTopic, error);
            } else {
                log.debug("Published bet {} to {}-{}@{}", bet.betId(),
                        result.getRecordMetadata().topic(),
                        result.getRecordMetadata().partition(),
                        result.getRecordMetadata().offset());
            }
        });
    }

    @Override
    public String topic() {
        return betsTopic;
    }
}
