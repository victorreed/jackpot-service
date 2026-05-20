package com.sportybet.jackpot.api;

import com.sportybet.jackpot.domain.Bet;
import com.sportybet.jackpot.infrastructure.BetRepository;
import com.sportybet.jackpot.infrastructure.BetPublisher;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/bets")
@Tag(name = "Bets", description = "Publishes bets onto the ingestion topic")
public class BetController {
    private final BetPublisher betPublisher;
    private final BetRepository betRepository;

    public BetController(BetPublisher betPublisher, BetRepository betRepository) {
        this.betPublisher = betPublisher;
        this.betRepository = betRepository;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Publish a bet to Kafka for asynchronous contribution")
    public PublishBetResponse publish(@Valid @RequestBody PublishBetRequest request) {
        Bet bet = request.toDomain();
        betRepository.saveIfAbsent(bet);
        betPublisher.publish(bet);
        return new PublishBetResponse("PUBLISHED", betPublisher.topic(), bet.betId());
    }

    @GetMapping
    @Operation(summary = "List accepted bets stored in memory")
    public List<Bet> list() {
        return betRepository.findAll();
    }
}
