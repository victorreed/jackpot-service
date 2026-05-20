package com.sportybet.jackpot.api;

import com.sportybet.jackpot.application.JackpotService;
import com.sportybet.jackpot.application.RewardEvaluation;
import com.sportybet.jackpot.domain.JackpotReward;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/rewards")
@Tag(name = "Rewards", description = "Evaluate and list jackpot rewards")
public class RewardController {
    private final JackpotService jackpotService;

    public RewardController(JackpotService jackpotService) {
        this.jackpotService = jackpotService;
    }

    @PostMapping("/evaluate")
    @Operation(summary = "Evaluate whether a previously credited bet won the jackpot")
    public RewardEvaluation evaluate(@Valid @RequestBody EvaluateRewardRequest request) {
        return jackpotService.evaluateReward(request.getBetId());
    }

    @GetMapping
    @Operation(summary = "List awarded rewards")
    public List<JackpotReward> list() {
        return jackpotService.rewards();
    }
}
