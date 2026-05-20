package com.sportybet.jackpot.api;

import com.sportybet.jackpot.application.JackpotNotFoundException;
import com.sportybet.jackpot.application.JackpotService;
import com.sportybet.jackpot.domain.Jackpot;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/jackpots")
@Tag(name = "Jackpots", description = "Jackpot configuration and pool inspection")
public class JackpotController {
    private final JackpotService jackpotService;

    public JackpotController(JackpotService jackpotService) {
        this.jackpotService = jackpotService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a jackpot configuration")
    public Jackpot create(@Valid @RequestBody CreateJackpotRequest request) {
        return jackpotService.createJackpot(request.toDomain());
    }

    @GetMapping
    @Operation(summary = "List all configured jackpots")
    public List<Jackpot> list() {
        return jackpotService.jackpots();
    }

    @GetMapping("/{jackpotId}")
    @Operation(summary = "Get a single jackpot by id")
    public Jackpot get(@PathVariable String jackpotId) {
        return jackpotService.jackpots().stream()
                .filter(j -> j.jackpotId().equals(jackpotId))
                .findFirst()
                .orElseThrow(() -> new JackpotNotFoundException(jackpotId));
    }
}
