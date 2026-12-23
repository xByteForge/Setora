--liquibase formatted sql

--changeset byteforge:005-stripe-webhook-reliability

ALTER TABLE subscriptions
    ADD COLUMN latest_stripe_event_created_at TIMESTAMP WITH TIME ZONE;

CREATE TABLE stripe_webhook_events (
                                       event_id VARCHAR(255) PRIMARY KEY,
                                       event_type VARCHAR(100) NOT NULL,
                                       processed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);