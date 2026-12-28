
--liquibase formatted sql

--changeset byteforge:004-create-subscriptions

CREATE TABLE subscriptions (
                               user_id INTEGER PRIMARY KEY,

                               plan VARCHAR(20) NOT NULL DEFAULT 'free',
                               billing_cycle VARCHAR(10),
                               status VARCHAR(30) NOT NULL DEFAULT 'free',

                               stripe_customer_id VARCHAR(255) UNIQUE,
                               stripe_subscription_id VARCHAR(255) UNIQUE,
                               stripe_price_id VARCHAR(255),

                               current_period_start TIMESTAMP WITH TIME ZONE,
                               current_period_end TIMESTAMP WITH TIME ZONE,
                               cancel_at_period_end BOOLEAN NOT NULL DEFAULT FALSE,
                               canceled_at TIMESTAMP WITH TIME ZONE,

                               payment_method_brand VARCHAR(30),
                               payment_method_last4 VARCHAR(4),
                               payment_method_exp_month INTEGER,
                               payment_method_exp_year INTEGER,

                               created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
                               updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

                               CONSTRAINT fk_subscriptions_user
                                   FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,

                               CONSTRAINT chk_subscription_plan
                                   CHECK (plan IN ('free', 'basic', 'pro', 'enterprise')),

                               CONSTRAINT chk_subscription_billing_cycle
                                   CHECK (billing_cycle IS NULL OR billing_cycle IN ('monthly', 'yearly')),

                               CONSTRAINT chk_subscription_status
                                   CHECK (status IN (
                                                     'free',
                                                     'incomplete',
                                                     'incomplete_expired',
                                                     'trialing',
                                                     'active',
                                                     'past_due',
                                                     'canceled',
                                                     'unpaid',
                                                     'paused'
                                       )),

                               CONSTRAINT chk_payment_method_exp_month
                                   CHECK (payment_method_exp_month IS NULL OR payment_method_exp_month BETWEEN 1 AND 12)
);

CREATE TABLE subscription_transactions (
                                           stripe_invoice_id VARCHAR(255) PRIMARY KEY,
                                           user_id INTEGER NOT NULL,

                                           amount BIGINT NOT NULL,
                                           currency VARCHAR(3) NOT NULL,
                                           status VARCHAR(20) NOT NULL,

                                           billing_reason VARCHAR(50),
                                           stripe_payment_intent_id VARCHAR(255),

                                           invoice_url TEXT,
                                           invoice_pdf_url TEXT,

                                           period_start TIMESTAMP WITH TIME ZONE,
                                           period_end TIMESTAMP WITH TIME ZONE,

                                           created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

                                           CONSTRAINT fk_subscription_transactions_user
                                               FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,

                                           CONSTRAINT chk_transaction_status
                                               CHECK (status IN ('draft', 'open', 'paid', 'uncollectible', 'void')),

                                           CONSTRAINT chk_transaction_amount
                                               CHECK (amount >= 0)
);

CREATE INDEX idx_subscription_transactions_user_created
    ON subscription_transactions(user_id, created_at DESC);

-- Create a default Free subscription for every existing user
INSERT INTO subscriptions (user_id, plan, status)
SELECT id, 'free', 'free'
FROM users
    ON CONFLICT (user_id) DO NOTHING;