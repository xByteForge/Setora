import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { API_BASE_URL } from './api.config';

export interface SubscriptionResponse {
  plan: string;
  billingCycle: string | null;
  status: string;
  currentPeriodStart: string | null;
  currentPeriodEnd: string | null;
  cancelAtPeriodEnd: boolean;
  canceledAt: string | null;
  paymentMethodBrand: string | null;
  paymentMethodLast4: string | null;
  paymentMethodExpMonth: number | null;
  paymentMethodExpYear: number | null;
}

export interface SubscriptionTransactionResponse {
  stripeInvoiceId: string;
  amount: number;
  currency: string;
  status: string;
  billingReason: string | null;
  invoiceUrl: string | null;
  invoicePdfUrl: string | null;
  periodStart: string | null;
  periodEnd: string | null;
  createdAt: string;
  plan: string | null;
  billingCycle: string | null;
}

export interface CreateCheckoutSessionRequest {
  plan: 'basic' | 'pro' | 'enterprise';
  billingCycle: 'monthly' | 'yearly';
}

export interface CheckoutSessionResponse {
  checkoutUrl: string;
}

export interface BillingPortalResponse {
  portalUrl: string;
}

export interface PlanLimitsResponse {
  employees: number;
  activeServices: number;
  monthlyBookings: number;
  businesses: number;
}

export interface ResourceUsageResponse {
  employees: number;
  activeServices: number;
  monthlyBookings: number;
  businesses: number;
}

export interface SubscriptionUsageResponse {
  plan: string;
  usage: ResourceUsageResponse;
  limits: PlanLimitsResponse;
}

export interface SubscriptionPlanPricesResponse {
  id: 'free' | 'basic' | 'pro' | 'enterprise';
  monthlyPrice: number;
  yearlyPrice: number;
  currency: string;
  limits: PlanLimitsResponse;
}

@Injectable({ providedIn: 'root' })
export class SubscriptionApi {
  private readonly http = inject(HttpClient);
  private readonly base = inject(API_BASE_URL);

  getMySubscription(): Observable<SubscriptionResponse> {
    return this.http.get<SubscriptionResponse>(`${this.base}/subscriptions/me`);
  }

  getUsage(): Observable<SubscriptionUsageResponse> {
    return this.http.get<SubscriptionUsageResponse>(`${this.base}/subscriptions/usage`);
  }

  getTransactions(): Observable<SubscriptionTransactionResponse[]> {
    return this.http.get<SubscriptionTransactionResponse[]>(
      `${this.base}/subscriptions/transactions`,
    );
  }

  createCheckoutSession(body: CreateCheckoutSessionRequest): Observable<CheckoutSessionResponse> {
    return this.http.post<CheckoutSessionResponse>(`${this.base}/subscriptions/checkout`, body);
  }

  createPortalSession(): Observable<BillingPortalResponse> {
    return this.http.post<BillingPortalResponse>(`${this.base}/subscriptions/portal`, {});
  }

  cancelSubscription(): Observable<void> {
    return this.http.post<void>(`${this.base}/subscriptions/cancel`, {});
  }

  reactivateSubscription(): Observable<void> {
    return this.http.post<void>(`${this.base}/subscriptions/reactivate`, {});
  }

  changePlan(body: CreateCheckoutSessionRequest): Observable<void> {
    return this.http.post<void>(`${this.base}/subscriptions/change-plan`, body);
  }

  getPlans(): Observable<SubscriptionPlanPricesResponse[]> {
    return this.http.get<SubscriptionPlanPricesResponse[]>(`${this.base}/subscriptions/plans`);
  }
}
