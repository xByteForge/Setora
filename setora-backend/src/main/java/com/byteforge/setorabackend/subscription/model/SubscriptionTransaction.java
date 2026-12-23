package com.byteforge.setorabackend.subscription.model;

import com.byteforge.setorabackend.user.User;
import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

@Entity
@Table(name = "subscription_transactions")
@Getter
@Setter
public class SubscriptionTransaction {

    @Id
    @Column(name = "stripe_invoice_id", nullable = false)
    private String stripeInvoiceId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private long amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(name = "billing_reason", length = 50)
    private String billingReason;

    @Column(name = "stripe_payment_intent_id")
    private String stripePaymentIntentId;

    @Column(name = "invoice_url", columnDefinition = "text")
    private String invoiceUrl;

    @Column(name = "invoice_pdf_url", columnDefinition = "text")
    private String invoicePdfUrl;

    @Column(name = "period_start")
    private Instant periodStart;

    @Column(name = "period_end")
    private Instant periodEnd;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(length = 20)
    private String plan;

    @Column(name = "billing_cycle", length = 10)
    private String billingCycle;
}
