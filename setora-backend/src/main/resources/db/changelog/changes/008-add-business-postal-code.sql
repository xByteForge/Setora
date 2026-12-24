--liquibase formatted sql

--changeset setora:008-add-business-postal-code
--comment: Adds optional postal_code column to businesses table for embedded Location.

ALTER TABLE public.businesses
    ADD COLUMN postal_code VARCHAR(20);

--rollback ALTER TABLE public.businesses DROP COLUMN postal_code;
