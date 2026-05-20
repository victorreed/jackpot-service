package com.sportybet.jackpot.infrastructure;

import com.sportybet.jackpot.application.JackpotNotFoundException;
import com.sportybet.jackpot.domain.Bet;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.kafka.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.serializer.ErrorHandlingDeserializer;
import org.springframework.kafka.support.serializer.JsonDeserializer;
import org.springframework.kafka.support.serializer.JsonSerializer;
import org.springframework.util.backoff.ExponentialBackOff;

import java.util.HashMap;
import java.util.Map;

/**
 * Production Kafka wiring.
 *
 * <p>Producer side: idempotent, acks=all, retries — exactly-once-effective
 * ingestion as long as the broker supports it (Kafka 0.11+).
 *
 * <p>Consumer side: manual ack, JSON deserialization wrapped in
 * {@link ErrorHandlingDeserializer} so a poison pill becomes a normal
 * exception that the error handler can route to a dead-letter topic with
 * exponential backoff between retries.
 */
@Configuration
@EnableKafka
@Profile("!mock-kafka")
public class KafkaConfig {

    public static final String DLT_SUFFIX = ".DLT";

    private final KafkaProperties kafkaProperties;
    private final String betsTopic;

    public KafkaConfig(KafkaProperties kafkaProperties,
                       @Value("${jackpot.kafka.bets-topic}") String betsTopic) {
        this.kafkaProperties = kafkaProperties;
        this.betsTopic = betsTopic;
    }

    // ----- Topics -----

    @Bean
    public NewTopic betsTopic() {
        return TopicBuilder.name(betsTopic)
                .partitions(3)
                .replicas(1)
                .config("min.insync.replicas", "1")
                .build();
    }

    @Bean
    public NewTopic betsDeadLetterTopic() {
        return TopicBuilder.name(betsTopic + DLT_SUFFIX)
                .partitions(3)
                .replicas(1)
                .build();
    }

    // ----- Producer -----

    @Bean
    public ProducerFactory<String, Bet> producerFactory() {
        Map<String, Object> props = new HashMap<>(kafkaProperties.buildProducerProperties(null));
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, JsonSerializer.class);
        props.put(ProducerConfig.ACKS_CONFIG, "all");
        props.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);
        props.put(ProducerConfig.RETRIES_CONFIG, Integer.MAX_VALUE);
        props.put(ProducerConfig.MAX_IN_FLIGHT_REQUESTS_PER_CONNECTION, 5);
        props.put(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, 120_000);
        props.put(ProducerConfig.COMPRESSION_TYPE_CONFIG, "lz4");
        return new DefaultKafkaProducerFactory<>(props);
    }

    @Bean
    public KafkaTemplate<String, Bet> kafkaTemplate(ProducerFactory<String, Bet> producerFactory) {
        return new KafkaTemplate<>(producerFactory);
    }

    // ----- Consumer -----

    @Bean
    public ConsumerFactory<String, Bet> consumerFactory() {
        Map<String, Object> props = new HashMap<>(kafkaProperties.buildConsumerProperties(null));
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, ErrorHandlingDeserializer.class);
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, ErrorHandlingDeserializer.class);
        props.put(ErrorHandlingDeserializer.KEY_DESERIALIZER_CLASS, StringDeserializer.class.getName());
        props.put(ErrorHandlingDeserializer.VALUE_DESERIALIZER_CLASS, JsonDeserializer.class.getName());
        props.put(JsonDeserializer.TRUSTED_PACKAGES, "com.sportybet.jackpot.*");
        props.put(JsonDeserializer.VALUE_DEFAULT_TYPE, Bet.class.getName());
        props.put(JsonDeserializer.USE_TYPE_INFO_HEADERS, false);
        props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        return new DefaultKafkaConsumerFactory<>(props);
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, Bet> betKafkaListenerContainerFactory(
            ConsumerFactory<String, Bet> consumerFactory,
            DefaultErrorHandler kafkaErrorHandler
    ) {
        ConcurrentKafkaListenerContainerFactory<String, Bet> factory =
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(consumerFactory);
        factory.setConcurrency(3);
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.MANUAL);
        factory.setCommonErrorHandler(kafkaErrorHandler);
        return factory;
    }

    // ----- Error handling -----

    @Bean
    public DeadLetterPublishingRecoverer deadLetterPublishingRecoverer(
            KafkaTemplate<String, Bet> kafkaTemplate
    ) {
        return new DeadLetterPublishingRecoverer(kafkaTemplate);
    }

    @Bean
    public DefaultErrorHandler kafkaErrorHandler(DeadLetterPublishingRecoverer recoverer) {
        ExponentialBackOff backOff = new ExponentialBackOff(500L, 2.0);
        backOff.setMaxElapsedTime(30_000L); // give up after 30s of retries
        DefaultErrorHandler handler = new DefaultErrorHandler(recoverer, backOff);
        // Poison pills and domain-validation errors should not be retried.
        handler.addNotRetryableExceptions(
                JackpotNotFoundException.class,
                IllegalArgumentException.class,
                org.springframework.kafka.support.serializer.DeserializationException.class
        );
        return handler;
    }
}
