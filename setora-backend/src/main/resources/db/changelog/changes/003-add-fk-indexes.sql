--liquibase formatted sql

--changeset setora:003-add-fk-indexes
--comment: PostgreSQL does not index FK columns automatically.
-- Not needed (already covered by a PK/UNIQUE that starts with the column):
--   work_schedules(employee_id, ...), employee_services(employee_id, ...),
--   reviews(appointment_id), employees(user_id), preferred_businesses(user_id, ...)
CREATE INDEX IF NOT EXISTS idx_employees_business_id ON public.employees (business_id);
CREATE INDEX IF NOT EXISTS idx_services_business_id ON public.services (business_id);
CREATE INDEX IF NOT EXISTS idx_services_service_type_id ON public.services (service_type_id);
CREATE INDEX IF NOT EXISTS idx_preferred_businesses_business ON public.preferred_businesses (business_id);
CREATE INDEX IF NOT EXISTS idx_employee_services_service_id ON public.employee_services (service_id);
CREATE INDEX IF NOT EXISTS idx_unavailable_slots_employee_id ON public.unavailable_slots (employee_id);
CREATE INDEX IF NOT EXISTS idx_appointments_employee_id ON public.appointments (employee_id);
CREATE INDEX IF NOT EXISTS idx_appointments_service_id ON public.appointments (service_id);
CREATE INDEX IF NOT EXISTS idx_appointments_client_id ON public.appointments (client_id);
CREATE INDEX IF NOT EXISTS idx_reviews_user_id ON public.reviews (user_id);
CREATE INDEX IF NOT EXISTS idx_refresh_tokens_user_id ON public.refresh_tokens (user_id);
CREATE INDEX IF NOT EXISTS idx_businesses_owner_id ON public.businesses (owner_id);
CREATE INDEX IF NOT EXISTS idx_businesses_category_id  ON public.businesses (category_id);
CREATE INDEX IF NOT EXISTS idx_service_types_category_id ON public.service_types (category_id);

--rollback DROP INDEX IF EXISTS public.idx_employees_business_id;
--rollback DROP INDEX IF EXISTS public.idx_services_business_id;
--rollback DROP INDEX IF EXISTS public.idx_services_service_type_id;
--rollback DROP INDEX IF EXISTS public.idx_preferred_businesses_business;
--rollback DROP INDEX IF EXISTS public.idx_employee_services_service_id;
--rollback DROP INDEX IF EXISTS public.idx_unavailable_slots_employee_id;
--rollback DROP INDEX IF EXISTS public.idx_appointments_employee_id;
--rollback DROP INDEX IF EXISTS public.idx_appointments_service_id;
--rollback DROP INDEX IF EXISTS public.idx_appointments_client_id;
--rollback DROP INDEX IF EXISTS public.idx_reviews_user_id;
--rollback DROP INDEX IF EXISTS public.idx_refresh_tokens_user_id;
--rollback DROP INDEX IF EXISTS public.idx_businesses_owner_id;
--rollback DROP INDEX IF EXISTS public.idx_businesses_category_id;
--rollback DROP INDEX IF EXISTS public.idx_service_types_category_id;
