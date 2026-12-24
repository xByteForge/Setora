--liquibase formatted sql

--changeset setora:008-add-business-location-fields
--comment: Adds optional postal_code and country columns to businesses table for embedded Location.

ALTER TABLE public.businesses
    ADD COLUMN postal_code VARCHAR(20),
    ADD COLUMN country VARCHAR(2) DEFAULT 'RO';

--rollback ALTER TABLE public.businesses DROP COLUMN postal_code, DROP COLUMN country;
