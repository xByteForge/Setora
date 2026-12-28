package com.byteforge.setorabackend.subscription;

import com.byteforge.setorabackend.subscription.config.StripeProperties;
import com.byteforge.setorabackend.subscription.dtos.SubscriptionPlanPricesResponseDto;
import com.stripe.StripeClient;
import com.stripe.exception.StripeException;
import com.stripe.model.Price;
import java.math.BigDecimal;
import java.util.Currency;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class SubscriptionPlansService {

    private final StripeClient stripeClient;
    private final StripeProperties stripeProperties;

    public List<SubscriptionPlanPricesResponseDto> getPlans() throws StripeException {
        StripeProperties.Prices prices = stripeProperties.getPrices();

        return List.of(
                createPlan("basic", prices.getBasicMonthly(), prices.getBasicYearly()),
                createPlan("pro", prices.getProMonthly(), prices.getProYearly()),
                createPlan("enterprise", prices.getEnterpriseMonthly(), prices.getEnterpriseYearly()));
    }

    private SubscriptionPlanPricesResponseDto createPlan(String planId, String monthlyPriceId, String yearlyPriceId)
            throws StripeException {

        Price monthly = retrievePrice(monthlyPriceId, planId + "-monthly");
        Price yearly = retrievePrice(yearlyPriceId, planId + "-yearly");

        String monthlyCurrency = monthly.getCurrency().toUpperCase(Locale.ROOT);
        String yearlyCurrency = yearly.getCurrency().toUpperCase(Locale.ROOT);

        if (!monthlyCurrency.equals(yearlyCurrency)) {
            throw new IllegalStateException("Monthly and yearly Stripe prices use different currencies for " + planId);
        }

        return new SubscriptionPlanPricesResponseDto(
                planId,
                toMajorUnits(monthly.getUnitAmount(), monthlyCurrency),
                toMajorUnits(yearly.getUnitAmount(), yearlyCurrency),
                monthlyCurrency);
    }

    private Price retrievePrice(String priceId, String description) throws StripeException {
        if (priceId == null || priceId.isBlank()) {
            throw new IllegalStateException("Stripe price ID is not configured for " + description);
        }

        return stripeClient.v1().prices().retrieve(priceId);
    }

    private BigDecimal toMajorUnits(Long amount, String currency) {
        if (amount == null) {
            throw new IllegalStateException("Stripe price has no unit amount for " + currency);
        }

        int fractionDigits = Currency.getInstance(currency).getDefaultFractionDigits();

        if (fractionDigits < 0) {
            throw new IllegalStateException("Unsupported currency precision: " + currency);
        }

        return BigDecimal.valueOf(amount, fractionDigits);
    }
}
