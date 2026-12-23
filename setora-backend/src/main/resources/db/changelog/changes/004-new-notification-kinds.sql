--liquibase formatted sql

--changeset setora:004-new-notification-kinds
--comment: Allows the new NotificationKind and ActionType constants in the enum check constraints.

ALTER TABLE public.notifications
    DROP CONSTRAINT notifications_kind_check,
    ADD CONSTRAINT notifications_kind_check CHECK (kind IN (
        'BOOKING_CONFIRMED', 'BOOKING_CANCELLED', 'REMINDER',
        'BOOKING_UPDATED', 'REVIEW_RECEIVED', 'EMPLOYMENT_CHANGED', 'REFUND_RECEIVED'));

ALTER TABLE public.notification_preferences
    DROP CONSTRAINT notification_preferences_kind_check,
    ADD CONSTRAINT notification_preferences_kind_check CHECK (kind IN (
        'BOOKING_CONFIRMED', 'BOOKING_CANCELLED', 'REMINDER',
        'BOOKING_UPDATED', 'REVIEW_RECEIVED', 'EMPLOYMENT_CHANGED', 'REFUND_RECEIVED'));

ALTER TABLE public.action_history
    DROP CONSTRAINT action_history_type_check,
    ADD CONSTRAINT action_history_type_check CHECK (type IN (
        'APPOINTMENT_CREATED', 'APPOINTMENT_UPDATED', 'APPOINTMENT_CANCELLED',
        'BUSINESS_CREATED', 'BUSINESS_DELETED',
        'EMPLOYEE_ADDED', 'EMPLOYEE_REMOVED',
        'REVIEW_CREATED', 'REVIEW_DELETED',
        'REFUND_ISSUED'));

--rollback ALTER TABLE public.notifications DROP CONSTRAINT notifications_kind_check, ADD CONSTRAINT notifications_kind_check CHECK (kind IN ('BOOKING_CONFIRMED', 'BOOKING_CANCELLED', 'REMINDER'));
--rollback ALTER TABLE public.notification_preferences DROP CONSTRAINT notification_preferences_kind_check, ADD CONSTRAINT notification_preferences_kind_check CHECK (kind IN ('BOOKING_CONFIRMED', 'BOOKING_CANCELLED', 'REMINDER'));
--rollback ALTER TABLE public.action_history DROP CONSTRAINT action_history_type_check, ADD CONSTRAINT action_history_type_check CHECK (type IN ('APPOINTMENT_CREATED', 'APPOINTMENT_UPDATED', 'APPOINTMENT_CANCELLED', 'BUSINESS_CREATED', 'BUSINESS_DELETED', 'EMPLOYEE_ADDED', 'EMPLOYEE_REMOVED', 'REVIEW_CREATED', 'REVIEW_DELETED'));
