package com.byteforge.setorabackend.subscription.config;

import com.stripe.StripeClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Slf4j
@Configuration
@EnableConfigurationProperties(StripeProperties.class)
@RequiredArgsConstructor
public class StripeConfig {

    private final StripeProperties stripeProperties;

    @Bean
    public StripeClient stripeClient() {
        log.info("Initializing Stripe client...");

        StripeClient client = new StripeClient(stripeProperties.getSecretKey());

        log.info("Stripe client initialized successfully.");
        log.info(
                "Stripe price IDs configured: Basic monthly={}, Basic yearly={}, Pro monthly={}, Pro yearly={}, Enterprise monthly={}, Enterprise yearly={}",
                isConfigured(stripeProperties.getPrices().getBasicMonthly()),
                isConfigured(stripeProperties.getPrices().getBasicYearly()),
                isConfigured(stripeProperties.getPrices().getProMonthly()),
                isConfigured(stripeProperties.getPrices().getProYearly()),
                isConfigured(stripeProperties.getPrices().getEnterpriseMonthly()),
                isConfigured(stripeProperties.getPrices().getEnterpriseYearly()));

        return client;
    }

    private boolean isConfigured(String value) {
        return value != null && !value.isBlank();
    }
}
