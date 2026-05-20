package com.sportybet.jackpot.api;

import com.sportybet.jackpot.application.ContributionNotFoundException;
import com.sportybet.jackpot.application.JackpotService;
import com.sportybet.jackpot.domain.JackpotContribution;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/contributions")
@Tag(name = "Contributions", description = "Inspect bet contributions credited to jackpots")
public class ContributionController {
    private final JackpotService jackpotService;

    public ContributionController(JackpotService jackpotService) {
        this.jackpotService = jackpotService;
    }

    @GetMapping
    @Operation(summary = "List all contributions")
    public List<JackpotContribution> list() {
        return jackpotService.contributions();
    }

    @GetMapping("/{betId}")
    @Operation(summary = "Get a contribution by bet id")
    public JackpotContribution get(@PathVariable String betId) {
        return jackpotService.contributions().stream()
                .filter(c -> c.betId().equals(betId))
                .findFirst()
                .orElseThrow(() -> new ContributionNotFoundException(betId));
    }
}
