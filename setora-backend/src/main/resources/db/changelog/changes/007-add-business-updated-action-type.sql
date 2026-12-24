--liquibase formatted sql

--changeset setora:007-add-business-updated-action-type
--comment: Allows the BUSINESS_UPDATED ActionType constant in the action_history check constraint.

ALTER TABLE public.action_history
    DROP CONSTRAINT action_history_type_check,
    ADD CONSTRAINT action_history_type_check CHECK (type IN (
        'APPOINTMENT_CREATED', 'APPOINTMENT_UPDATED', 'APPOINTMENT_CANCELLED',
        'BUSINESS_CREATED', 'BUSINESS_UPDATED', 'BUSINESS_DELETED',
        'EMPLOYEE_ADDED', 'EMPLOYEE_REMOVED',
        'REVIEW_CREATED', 'REVIEW_DELETED',
        'REFUND_ISSUED'));

--rollback ALTER TABLE public.action_history DROP CONSTRAINT action_history_type_check, ADD CONSTRAINT action_history_type_check CHECK (type IN ('APPOINTMENT_CREATED', 'APPOINTMENT_UPDATED', 'APPOINTMENT_CANCELLED', 'BUSINESS_CREATED', 'BUSINESS_DELETED', 'EMPLOYEE_ADDED', 'EMPLOYEE_REMOVED', 'REVIEW_CREATED', 'REVIEW_DELETED', 'REFUND_ISSUED'));
