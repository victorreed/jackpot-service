package com.sportybet.jackpot;

import com.sportybet.jackpot.api.CreateJackpotRequest;
import com.sportybet.jackpot.api.EvaluateRewardRequest;
import com.sportybet.jackpot.api.PublishBetRequest;
import com.sportybet.jackpot.domain.ContributionType;
import com.sportybet.jackpot.domain.RewardType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * End-to-end smoke test exercising the full HTTP -> Kafka -> consumer ->
 * evaluator path against embedded Kafka.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@EmbeddedKafka(partitions = 1, topics = {"jackpot-bets", "jackpot-bets.DLT"})
@TestPropertySource(properties = {
        "spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}",
        "spring.kafka.consumer.auto-offset-reset=earliest"
})
class JackpotApplicationTest {
    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void publishesBetToKafkaConsumerCreatesContributionAndRewardCanBeEvaluated() {
        CreateJackpotRequest jackpot = new CreateJackpotRequest();
        jackpot.setJackpotId("daily-jackpot");
        jackpot.setInitialPool(new BigDecimal("1000.00"));
        jackpot.setContributionType(ContributionType.FIXED_PERCENTAGE);
        jackpot.setContributionPercentage(new BigDecimal("0.05"));
        jackpot.setRewardType(RewardType.FIXED_CHANCE);
        jackpot.setRewardChance(new BigDecimal("0.02"));

        ResponseEntity<String> jackpotResponse = restTemplate.postForEntity(url("/api/jackpots"), jackpot, String.class);
        assertThat(jackpotResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        PublishBetRequest bet = new PublishBetRequest();
        bet.setBetId("bet-smoke-1");
        bet.setUserId("user-1");
        bet.setJackpotId("daily-jackpot");
        bet.setBetAmount(new BigDecimal("100.00"));

        ResponseEntity<String> betResponse = restTemplate.postForEntity(url("/api/bets"), bet, String.class);
        assertThat(betResponse.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(restTemplate.getForObject(url("/api/bets"), String.class))
                .contains("\"betId\":\"bet-smoke-1\"");

        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            String contributions = restTemplate.getForObject(url("/api/contributions"), String.class);
            assertThat(contributions).contains("\"betId\":\"bet-smoke-1\"");
            assertThat(contributions).contains("\"contributionAmount\":5.00");
            assertThat(contributions).contains("\"currentJackpotAmount\":1005.00");
        });

        EvaluateRewardRequest evaluationRequest = new EvaluateRewardRequest();
        evaluationRequest.setBetId("bet-smoke-1");

        ResponseEntity<String> rewardResponse = restTemplate.postForEntity(
                url("/api/rewards/evaluate"),
                new HttpEntity<>(evaluationRequest),
                String.class
        );

        assertThat(rewardResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(rewardResponse.getBody()).contains("\"betId\":\"bet-smoke-1\"");
        assertThat(rewardResponse.getBody()).contains("\"chance\":0.02");
    }

    @Test
    void unknownBetReturns404ProblemDetail() {
        EvaluateRewardRequest request = new EvaluateRewardRequest();
        request.setBetId("missing-bet");

        ResponseEntity<String> response = restTemplate.postForEntity(
                url("/api/rewards/evaluate"),
                new HttpEntity<>(request),
                String.class
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).contains("\"title\":\"Contribution not found\"");
    }

    private String url(String path) {
        return "http://localhost:" + port + path;
    }
}
