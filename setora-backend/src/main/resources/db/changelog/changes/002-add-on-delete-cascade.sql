--liquibase formatted sql

--changeset setora:002-add-on-delete-cascade
--comment: Delete rules. Owned children CASCADE, users are soft-deleted (RESTRICT), lookups SET NULL.

-- Business-owned hierarchy (CASCADE)
ALTER TABLE public.employees
    DROP CONSTRAINT fk_employees_business,
    ADD CONSTRAINT fk_employees_business
        FOREIGN KEY (business_id) REFERENCES public.businesses(id) ON DELETE CASCADE;

ALTER TABLE public.services
    DROP CONSTRAINT fk_services_business,
    ADD CONSTRAINT fk_services_business
        FOREIGN KEY (business_id) REFERENCES public.businesses(id) ON DELETE CASCADE;

ALTER TABLE public.preferred_businesses
    DROP CONSTRAINT fk_preferred_businesses_business,
    ADD CONSTRAINT fk_preferred_businesses_business
        FOREIGN KEY (business_id) REFERENCES public.businesses(id) ON DELETE CASCADE;

-- Employee-owned data (CASCADE)
ALTER TABLE public.employee_services
    DROP CONSTRAINT fk_employee_services_employee,
    ADD CONSTRAINT fk_employee_services_employee
        FOREIGN KEY (employee_id) REFERENCES public.employees(id) ON DELETE CASCADE;

ALTER TABLE public.work_schedules
    DROP CONSTRAINT fk_work_schedules_employee,
    ADD CONSTRAINT fk_work_schedules_employee
        FOREIGN KEY (employee_id) REFERENCES public.employees(id) ON DELETE CASCADE;

ALTER TABLE public.unavailable_slots
    DROP CONSTRAINT fk_unavailable_slots_employee,
    ADD CONSTRAINT fk_unavailable_slots_employee
        FOREIGN KEY (employee_id) REFERENCES public.employees(id) ON DELETE CASCADE;

ALTER TABLE public.appointments
    DROP CONSTRAINT fk_appointments_employee,
    ADD CONSTRAINT fk_appointments_employee
        FOREIGN KEY (employee_id) REFERENCES public.employees(id) ON DELETE CASCADE;

-- Service and appointment children (CASCADE)
ALTER TABLE public.employee_services
    DROP CONSTRAINT fk_employee_services_service,
    ADD CONSTRAINT fk_employee_services_service
        FOREIGN KEY (service_id) REFERENCES public.services(id) ON DELETE CASCADE;

ALTER TABLE public.appointments
    DROP CONSTRAINT fk_appointments_service,
    ADD CONSTRAINT fk_appointments_service
        FOREIGN KEY (service_id) REFERENCES public.services(id) ON DELETE CASCADE;

ALTER TABLE public.reviews
    DROP CONSTRAINT fk_reviews_appointment,
    ADD CONSTRAINT fk_reviews_appointment
        FOREIGN KEY (appointment_id) REFERENCES public.appointments(id) ON DELETE CASCADE;

-- Purely user-owned data (CASCADE)
ALTER TABLE public.refresh_tokens
    DROP CONSTRAINT fk_refresh_tokens_user,
    ADD CONSTRAINT fk_refresh_tokens_user
        FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;

ALTER TABLE public.preferred_businesses
    DROP CONSTRAINT fk_preferred_businesses_user,
    ADD CONSTRAINT fk_preferred_businesses_user
        FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE CASCADE;

-- User references to shared business data (RESTRICT)
-- Users are soft-deleted (users.is_deleted). A hard delete must never remove a
-- business, an employee record, or a business's appointment/review history.
ALTER TABLE public.businesses
    DROP CONSTRAINT fk_businesses_owner,
    ADD CONSTRAINT fk_businesses_owner
        FOREIGN KEY (owner_id) REFERENCES public.users(id) ON DELETE RESTRICT;

ALTER TABLE public.employees
    DROP CONSTRAINT fk_employees_user,
    ADD CONSTRAINT fk_employees_user
        FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE RESTRICT;

ALTER TABLE public.appointments
    DROP CONSTRAINT fk_appointments_client,
    ADD CONSTRAINT fk_appointments_client
        FOREIGN KEY (client_id) REFERENCES public.users(id) ON DELETE RESTRICT;

ALTER TABLE public.reviews
    DROP CONSTRAINT fk_reviews_user,
    ADD CONSTRAINT fk_reviews_user
        FOREIGN KEY (user_id) REFERENCES public.users(id) ON DELETE RESTRICT;

-- Optional lookup references (SET NULL)
-- Deleting a category or service type keeps the rows that point to it.
ALTER TABLE public.businesses
    DROP CONSTRAINT fk_businesses_category,
    ADD CONSTRAINT fk_businesses_category
        FOREIGN KEY (category_id) REFERENCES public.categories(id) ON DELETE SET NULL;

ALTER TABLE public.service_types
    DROP CONSTRAINT fk_service_types_category,
    ADD CONSTRAINT fk_service_types_category
        FOREIGN KEY (category_id) REFERENCES public.categories(id) ON DELETE SET NULL;

ALTER TABLE public.services
    DROP CONSTRAINT fk_services_service_type,
    ADD CONSTRAINT fk_services_service_type
        FOREIGN KEY (service_type_id) REFERENCES public.service_types(id) ON DELETE SET NULL;

--rollback ALTER TABLE public.employees DROP CONSTRAINT fk_employees_business, ADD CONSTRAINT fk_employees_business FOREIGN KEY (business_id) REFERENCES public.businesses(id);
--rollback ALTER TABLE public.services DROP CONSTRAINT fk_services_business, ADD CONSTRAINT fk_services_business FOREIGN KEY (business_id) REFERENCES public.businesses(id);
--rollback ALTER TABLE public.preferred_businesses DROP CONSTRAINT fk_preferred_businesses_business, ADD CONSTRAINT fk_preferred_businesses_business FOREIGN KEY (business_id) REFERENCES public.businesses(id);
--rollback ALTER TABLE public.employee_services DROP CONSTRAINT fk_employee_services_employee, ADD CONSTRAINT fk_employee_services_employee FOREIGN KEY (employee_id) REFERENCES public.employees(id);
--rollback ALTER TABLE public.work_schedules DROP CONSTRAINT fk_work_schedules_employee, ADD CONSTRAINT fk_work_schedules_employee FOREIGN KEY (employee_id) REFERENCES public.employees(id);
--rollback ALTER TABLE public.unavailable_slots DROP CONSTRAINT fk_unavailable_slots_employee, ADD CONSTRAINT fk_unavailable_slots_employee FOREIGN KEY (employee_id) REFERENCES public.employees(id);
--rollback ALTER TABLE public.appointments DROP CONSTRAINT fk_appointments_employee, ADD CONSTRAINT fk_appointments_employee FOREIGN KEY (employee_id) REFERENCES public.employees(id);
--rollback ALTER TABLE public.employee_services DROP CONSTRAINT fk_employee_services_service, ADD CONSTRAINT fk_employee_services_service FOREIGN KEY (service_id) REFERENCES public.services(id);
--rollback ALTER TABLE public.appointments DROP CONSTRAINT fk_appointments_service, ADD CONSTRAINT fk_appointments_service FOREIGN KEY (service_id) REFERENCES public.services(id);
--rollback ALTER TABLE public.reviews DROP CONSTRAINT fk_reviews_appointment, ADD CONSTRAINT fk_reviews_appointment FOREIGN KEY (appointment_id) REFERENCES public.appointments(id);
--rollback ALTER TABLE public.refresh_tokens DROP CONSTRAINT fk_refresh_tokens_user, ADD CONSTRAINT fk_refresh_tokens_user FOREIGN KEY (user_id) REFERENCES public.users(id);
--rollback ALTER TABLE public.preferred_businesses DROP CONSTRAINT fk_preferred_businesses_user, ADD CONSTRAINT fk_preferred_businesses_user FOREIGN KEY (user_id) REFERENCES public.users(id);
--rollback ALTER TABLE public.businesses DROP CONSTRAINT fk_businesses_owner, ADD CONSTRAINT fk_businesses_owner FOREIGN KEY (owner_id) REFERENCES public.users(id);
--rollback ALTER TABLE public.employees DROP CONSTRAINT fk_employees_user, ADD CONSTRAINT fk_employees_user FOREIGN KEY (user_id) REFERENCES public.users(id);
--rollback ALTER TABLE public.appointments DROP CONSTRAINT fk_appointments_client, ADD CONSTRAINT fk_appointments_client FOREIGN KEY (client_id) REFERENCES public.users(id);
--rollback ALTER TABLE public.reviews DROP CONSTRAINT fk_reviews_user, ADD CONSTRAINT fk_reviews_user FOREIGN KEY (user_id) REFERENCES public.users(id);
--rollback ALTER TABLE public.businesses DROP CONSTRAINT fk_businesses_category, ADD CONSTRAINT fk_businesses_category FOREIGN KEY (category_id) REFERENCES public.categories(id);
--rollback ALTER TABLE public.service_types DROP CONSTRAINT fk_service_types_category, ADD CONSTRAINT fk_service_types_category FOREIGN KEY (category_id) REFERENCES public.categories(id);
--rollback ALTER TABLE public.services DROP CONSTRAINT fk_services_service_type, ADD CONSTRAINT fk_services_service_type FOREIGN KEY (service_type_id) REFERENCES public.service_types(id);
