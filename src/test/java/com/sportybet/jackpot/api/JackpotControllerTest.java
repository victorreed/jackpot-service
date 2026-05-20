package com.sportybet.jackpot.api;

import com.sportybet.jackpot.application.JackpotNotFoundException;
import com.sportybet.jackpot.application.JackpotService;
import com.sportybet.jackpot.domain.ContributionType;
import com.sportybet.jackpot.domain.Jackpot;
import com.sportybet.jackpot.domain.RewardType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(JackpotController.class)
class JackpotControllerTest {
    @Autowired private MockMvc mvc;
    @MockBean private JackpotService service;

    @Test
    void createReturns201() throws Exception {
        Jackpot jackpot = Jackpot.newJackpot(
                "j1", new BigDecimal("100.00"), new BigDecimal("1000.00"),
                ContributionType.FIXED_PERCENTAGE, new BigDecimal("0.05"), null, null,
                RewardType.FIXED_CHANCE, new BigDecimal("0.05"), null);
        when(service.createJackpot(any())).thenReturn(jackpot);

        mvc.perform(post("/api/jackpots")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"jackpotId":"j1","initialPool":100.00,"contributionType":"FIXED_PERCENTAGE",
                                 "contributionPercentage":0.05,"rewardType":"FIXED_CHANCE","rewardChance":0.05}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.jackpotId").value("j1"))
                .andExpect(jsonPath("$.currentPool").value(100.00));
    }

    @Test
    void createReturns400OnValidationFailure() throws Exception {
        mvc.perform(post("/api/jackpots")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"jackpotId":"","initialPool":-1,"contributionType":"FIXED_PERCENTAGE",
                                 "rewardType":"FIXED_CHANCE"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors").exists());
    }

    @Test
    void getUnknownJackpotReturns404() throws Exception {
        when(service.jackpots()).thenReturn(List.of());

        mvc.perform(get("/api/jackpots/missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Jackpot not found"));
    }
}
