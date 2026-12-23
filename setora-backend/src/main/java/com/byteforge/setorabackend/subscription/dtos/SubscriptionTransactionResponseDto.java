package com.byteforge.setorabackend.subscription.dtos;

import java.time.Instant;

public record SubscriptionTransactionResponseDto(
        String stripeInvoiceId,
        long amount,
        String currency,
        String status,
        String billingReason,
        String plan,
        String billingCycle,
        String invoiceUrl,
        String invoicePdfUrl,
        Instant periodStart,
        Instant periodEnd,
        Instant createdAt) {}
