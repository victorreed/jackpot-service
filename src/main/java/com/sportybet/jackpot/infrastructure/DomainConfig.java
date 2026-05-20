package com.sportybet.jackpot.infrastructure;

import com.sportybet.jackpot.domain.PolicyFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DomainConfig {
    @Bean
    public PolicyFactory policyFactory() {
        return new PolicyFactory();
    }
}
