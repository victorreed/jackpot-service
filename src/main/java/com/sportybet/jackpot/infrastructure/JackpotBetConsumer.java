package com.sportybet.jackpot.infrastructure;

import com.sportybet.jackpot.application.JackpotNotFoundException;
import com.sportybet.jackpot.application.JackpotService;
import com.sportybet.jackpot.domain.Bet;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Kafka entrypoint for bet ingestion.
 *
 * <p>Runs with manual acks: the offset is committed only after
 * {@link JackpotService#contribute} returns successfully. On failure, the
 * configured {@link org.springframework.kafka.listener.DefaultErrorHandler}
 * retries with backoff and ultimately publishes the record to the DLT
 * (see {@link KafkaConfig}).
 *
 * <p>Domain validation errors (unknown jackpotId) are <em>not</em> retried —
 * they go straight to the DLT to avoid head-of-line blocking on a poison pill.
 */
@Component
@Profile("!mock-kafka")
public class JackpotBetConsumer {
    private static final Logger log = LoggerFactory.getLogger(JackpotBetConsumer.class);

    private final JackpotService jackpotService;

    public JackpotBetConsumer(JackpotService jackpotService) {
        this.jackpotService = jackpotService;
    }

    @KafkaListener(
            topics = "${jackpot.kafka.bets-topic}",
            groupId = "${spring.kafka.consumer.group-id}",
            containerFactory = "betKafkaListenerContainerFactory"
    )
    public void consume(ConsumerRecord<String, Bet> record, Acknowledgment ack) {
        Bet bet = record.value();
        String correlationId = headerValue(record, KafkaBetPublisher.CORRELATION_HEADER)
                .orElse(UUID.randomUUID().toString());
        MDC.put("correlationId", correlationId);
        MDC.put("betId", bet.betId());
        MDC.put("jackpotId", bet.jackpotId());
        try {
            log.info("Consumed bet {} from {}-{}@{}", bet.betId(),
                    record.topic(), record.partition(), record.offset());
            jackpotService.contribute(bet);
            ack.acknowledge();
        } catch (JackpotNotFoundException poison) {
            // Non-retryable: ack-and-route is handled by the error handler.
            // We rethrow so DefaultErrorHandler classifies it via not-retryable.
            log.warn("Routing bet {} to DLT (unknown jackpot {})", bet.betId(), bet.jackpotId());
            throw poison;
        } catch (RuntimeException retryable) {
            log.warn("Failing to process bet {} — will retry", bet.betId(), retryable);
            throw retryable;
        } finally {
            MDC.clear();
        }
    }

    private java.util.Optional<String> headerValue(ConsumerRecord<?, ?> record, String name) {
        Header header = record.headers().lastHeader(name);
        return header == null
                ? java.util.Optional.empty()
                : java.util.Optional.of(new String(header.value(), StandardCharsets.UTF_8));
    }
}
