--liquibase formatted sql

--changeset setora:005-business-transfers
--comment: Adds business ownership transfer requests, a reference id on notifications and the new enum constants.

CREATE SEQUENCE public.business_transfers_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE TABLE public.business_transfers (
    id integer NOT NULL,
    business_id integer NOT NULL,
    from_user_id integer NOT NULL,
    to_user_id integer NOT NULL,
    status character varying(255) NOT NULL,
    created_at timestamp(6) with time zone NOT NULL,
    resolved_at timestamp(6) with time zone,
    CONSTRAINT business_transfers_pkey PRIMARY KEY (id),
    CONSTRAINT business_transfers_status_check CHECK (status IN ('PENDING', 'ACCEPTED', 'DECLINED', 'CANCELLED')),
    CONSTRAINT fk_business_transfers_business
        FOREIGN KEY (business_id) REFERENCES public.businesses(id) ON DELETE CASCADE,
    CONSTRAINT fk_business_transfers_from_user
        FOREIGN KEY (from_user_id) REFERENCES public.users(id) ON DELETE CASCADE,
    CONSTRAINT fk_business_transfers_to_user
        FOREIGN KEY (to_user_id) REFERENCES public.users(id) ON DELETE CASCADE
);

-- at most one pending request per business
CREATE UNIQUE INDEX uk_business_transfers_pending
    ON public.business_transfers (business_id) WHERE status = 'PENDING';
CREATE INDEX idx_business_transfers_from_user ON public.business_transfers (from_user_id);
CREATE INDEX idx_business_transfers_to_user ON public.business_transfers (to_user_id, status);

ALTER TABLE public.notifications ADD COLUMN reference_id bigint;

ALTER TABLE public.notifications
    DROP CONSTRAINT notifications_kind_check,
    ADD CONSTRAINT notifications_kind_check CHECK (kind IN (
        'BOOKING_CONFIRMED', 'BOOKING_CANCELLED', 'REMINDER',
        'BOOKING_UPDATED', 'REVIEW_RECEIVED', 'EMPLOYMENT_CHANGED', 'REFUND_RECEIVED',
        'BUSINESS_TRANSFER'));

ALTER TABLE public.notification_preferences
    DROP CONSTRAINT notification_preferences_kind_check,
    ADD CONSTRAINT notification_preferences_kind_check CHECK (kind IN (
        'BOOKING_CONFIRMED', 'BOOKING_CANCELLED', 'REMINDER',
        'BOOKING_UPDATED', 'REVIEW_RECEIVED', 'EMPLOYMENT_CHANGED', 'REFUND_RECEIVED',
        'BUSINESS_TRANSFER'));

ALTER TABLE public.action_history
    DROP CONSTRAINT action_history_type_check,
    ADD CONSTRAINT action_history_type_check CHECK (type IN (
        'APPOINTMENT_CREATED', 'APPOINTMENT_UPDATED', 'APPOINTMENT_CANCELLED',
        'BUSINESS_CREATED', 'BUSINESS_DELETED',
        'EMPLOYEE_ADDED', 'EMPLOYEE_REMOVED',
        'REVIEW_CREATED', 'REVIEW_DELETED',
        'REFUND_ISSUED',
        'BUSINESS_TRANSFER_REQUESTED', 'BUSINESS_TRANSFER_ACCEPTED',
        'BUSINESS_TRANSFER_DECLINED', 'BUSINESS_TRANSFER_CANCELLED'));

--rollback ALTER TABLE public.action_history DROP CONSTRAINT action_history_type_check, ADD CONSTRAINT action_history_type_check CHECK (type IN ('APPOINTMENT_CREATED', 'APPOINTMENT_UPDATED', 'APPOINTMENT_CANCELLED', 'BUSINESS_CREATED', 'BUSINESS_DELETED', 'EMPLOYEE_ADDED', 'EMPLOYEE_REMOVED', 'REVIEW_CREATED', 'REVIEW_DELETED', 'REFUND_ISSUED'));
--rollback ALTER TABLE public.notification_preferences DROP CONSTRAINT notification_preferences_kind_check, ADD CONSTRAINT notification_preferences_kind_check CHECK (kind IN ('BOOKING_CONFIRMED', 'BOOKING_CANCELLED', 'REMINDER', 'BOOKING_UPDATED', 'REVIEW_RECEIVED', 'EMPLOYMENT_CHANGED', 'REFUND_RECEIVED'));
--rollback ALTER TABLE public.notifications DROP CONSTRAINT notifications_kind_check, ADD CONSTRAINT notifications_kind_check CHECK (kind IN ('BOOKING_CONFIRMED', 'BOOKING_CANCELLED', 'REMINDER', 'BOOKING_UPDATED', 'REVIEW_RECEIVED', 'EMPLOYMENT_CHANGED', 'REFUND_RECEIVED'));
--rollback ALTER TABLE public.notifications DROP COLUMN reference_id;
--rollback DROP TABLE IF EXISTS public.business_transfers;
--rollback DROP SEQUENCE IF EXISTS public.business_transfers_seq;
