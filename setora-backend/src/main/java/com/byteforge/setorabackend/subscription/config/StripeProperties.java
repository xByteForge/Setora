package com.byteforge.setorabackend.subscription.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "stripe")
public class StripeProperties {

    private String secretKey;
    private String webhookSecret;
    private Prices prices = new Prices();
    private Checkout checkout = new Checkout();
    private Portal portal = new Portal();

    @Getter
    @Setter
    public static class Prices {
        private String basicMonthly;
        private String basicYearly;
        private String proMonthly;
        private String proYearly;
        private String enterpriseMonthly;
        private String enterpriseYearly;
    }

    @Getter
    @Setter
    public static class Checkout {
        private String successUrl;
        private String cancelUrl;
    }

    @Getter
    @Setter
    public static class Portal {
        private String returnUrl;
    }
}
