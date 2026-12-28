--liquibase formatted sql

--changeset byteforge:006-subscription-transaction-plan
ALTER TABLE subscription_transactions
    ADD COLUMN IF NOT EXISTS plan VARCHAR(20),
    ADD COLUMN IF NOT EXISTS billing_cycle VARCHAR(10);