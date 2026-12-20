--liquibase formatted sql

--changeset setora:001-init

--
-- Name: unaccent; Type: EXTENSION; Schema: -; Owner: -
--

CREATE EXTENSION IF NOT EXISTS unaccent WITH SCHEMA public;

COMMENT ON EXTENSION unaccent IS 'text search dictionary that removes accents';

--
-- Tables & Sequences
--

CREATE TABLE public.action_history (
    actor_id integer NOT NULL,
    id bigint NOT NULL,
    occurred_at timestamp(6) with time zone NOT NULL,
    title character varying(255) NOT NULL,
    type character varying(255) NOT NULL,
    payload jsonb,
    CONSTRAINT action_history_type_check CHECK (((type)::text = ANY ((ARRAY['APPOINTMENT_CREATED'::character varying, 'APPOINTMENT_UPDATED'::character varying, 'APPOINTMENT_CANCELLED'::character varying, 'BUSINESS_CREATED'::character varying, 'BUSINESS_DELETED'::character varying, 'EMPLOYEE_ADDED'::character varying, 'EMPLOYEE_REMOVED'::character varying, 'REVIEW_CREATED'::character varying, 'REVIEW_DELETED'::character varying])::text[])))
);

CREATE SEQUENCE public.action_history_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE TABLE public.appointments (
    client_id integer,
    employee_id integer NOT NULL,
    id integer NOT NULL,
    price_at_appointment numeric(10,2) NOT NULL,
    service_id integer NOT NULL,
    created_at timestamp(6) with time zone NOT NULL,
    ends_at timestamp(6) with time zone NOT NULL,
    starts_at timestamp(6) with time zone NOT NULL,
    client_email character varying(255),
    client_name character varying(255),
    client_note character varying(255),
    client_phone character varying(255),
    payment_method character varying(255) NOT NULL,
    status character varying(255) NOT NULL,
    CONSTRAINT appointments_payment_method_check CHECK (((payment_method)::text = ANY ((ARRAY['PHYSICAL'::character varying, 'ONLINE'::character varying, 'PHYSICAL_OR_ONLINE'::character varying])::text[]))),
    CONSTRAINT appointments_status_check CHECK (((status)::text = ANY ((ARRAY['CONFIRMED'::character varying, 'CANCELLED'::character varying, 'UNAVAILABLE'::character varying])::text[]))),
    CONSTRAINT chk_appointment_client CHECK ((((client_id IS NOT NULL) AND (client_name IS NULL) AND (client_email IS NULL) AND (client_phone IS NULL)) OR ((client_id IS NULL) AND (client_name IS NOT NULL) AND ((client_email IS NOT NULL) OR (client_phone IS NOT NULL))))),
    CONSTRAINT chk_appointment_dates_price CHECK (((ends_at > starts_at) AND (price_at_appointment >= (0)::numeric)))
);

CREATE SEQUENCE public.appointments_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE TABLE public.businesses (
    category_id integer,
    id integer NOT NULL,
    latitude double precision,
    longitude double precision,
    owner_id integer NOT NULL,
    time_slice integer,
    created_at timestamp(6) with time zone NOT NULL,
    address character varying(255),
    description text,
    email character varying(255) NOT NULL,
    location_name character varying(255),
    name text NOT NULL,
    phone text,
    slug text NOT NULL,
    thumbnail_url text,
    timezone character varying(255) NOT NULL,
    photo_urls text[],
    tags text[],
    CONSTRAINT chk_business_coordinates CHECK ((((latitude >= ('-90'::integer)::double precision) AND (latitude <= (90)::double precision)) AND ((longitude >= ('-180'::integer)::double precision) AND (longitude <= (180)::double precision))))
);

CREATE SEQUENCE public.businesses_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE TABLE public.categories (
    id integer NOT NULL,
    name character varying(100) NOT NULL
);

CREATE SEQUENCE public.categories_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE TABLE public.employee_services (
    employee_id integer NOT NULL,
    service_id integer NOT NULL
);

CREATE TABLE public.employees (
    business_id integer NOT NULL,
    id integer NOT NULL,
    is_active boolean NOT NULL,
    user_id integer NOT NULL,
    employment_role character varying(255)
);

CREATE SEQUENCE public.employees_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE TABLE public.notification_preferences (
    enabled boolean NOT NULL,
    user_id integer NOT NULL,
    id bigint NOT NULL,
    channel character varying(255) NOT NULL,
    kind character varying(255) NOT NULL,
    CONSTRAINT notification_preferences_channel_check CHECK (((channel)::text = ANY ((ARRAY['EMAIL'::character varying, 'SMS'::character varying])::text[]))),
    CONSTRAINT notification_preferences_kind_check CHECK (((kind)::text = ANY ((ARRAY['BOOKING_CONFIRMED'::character varying, 'BOOKING_CANCELLED'::character varying, 'REMINDER'::character varying])::text[])))
);

CREATE SEQUENCE public.notification_preferences_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE TABLE public.notifications (
    is_read boolean NOT NULL,
    recipient_id integer NOT NULL,
    created_at timestamp(6) with time zone NOT NULL,
    id bigint NOT NULL,
    body character varying(255) NOT NULL,
    kind character varying(255) NOT NULL,
    title character varying(255) NOT NULL,
    CONSTRAINT notifications_kind_check CHECK (((kind)::text = ANY ((ARRAY['BOOKING_CONFIRMED'::character varying, 'BOOKING_CANCELLED'::character varying, 'REMINDER'::character varying])::text[])))
);

CREATE SEQUENCE public.notifications_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE TABLE public.preferred_businesses (
    business_id integer NOT NULL,
    id integer NOT NULL,
    user_id integer NOT NULL
);

CREATE SEQUENCE public.preferred_businesses_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE TABLE public.refresh_tokens (
    id integer NOT NULL,
    user_id integer NOT NULL,
    created_at timestamp(6) with time zone NOT NULL,
    expires_at timestamp(6) with time zone NOT NULL,
    revoked_at timestamp(6) with time zone,
    token_id character varying(64) NOT NULL
);

CREATE SEQUENCE public.refresh_tokens_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE TABLE public.reviews (
    appointment_id integer NOT NULL,
    id integer NOT NULL,
    rating smallint NOT NULL,
    user_id integer NOT NULL,
    published_at timestamp(6) with time zone NOT NULL,
    content character varying(1000),
    CONSTRAINT chk_review_rating CHECK (((rating >= 1) AND (rating <= 5)))
);

CREATE SEQUENCE public.reviews_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE TABLE public.service_types (
    category_id integer,
    id integer NOT NULL,
    name character varying(100) NOT NULL
);

ALTER TABLE public.service_types ALTER COLUMN id ADD GENERATED BY DEFAULT AS IDENTITY (
    SEQUENCE NAME public.service_types_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);

CREATE TABLE public.services (
    business_id integer NOT NULL,
    duration_minutes integer NOT NULL,
    id integer NOT NULL,
    is_active boolean NOT NULL,
    price numeric(10,2) NOT NULL,
    service_type_id integer,
    description text,
    name text NOT NULL,
    payment_method character varying(255) NOT NULL,
    CONSTRAINT services_check CHECK (((price >= (0)::numeric) AND (duration_minutes > 0))),
    CONSTRAINT services_payment_method_check CHECK (((payment_method)::text = ANY ((ARRAY['PHYSICAL'::character varying, 'ONLINE'::character varying, 'PHYSICAL_OR_ONLINE'::character varying])::text[])))
);

CREATE SEQUENCE public.services_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE TABLE public.unavailable_slots (
    employee_id integer NOT NULL,
    end_time time(0) without time zone NOT NULL,
    id integer NOT NULL,
    specific_date date,
    start_time time(0) without time zone NOT NULL,
    day_of_week character varying(255),
    reason text,
    type character varying(255) NOT NULL,
    CONSTRAINT unavailable_slots_check CHECK ((((specific_date IS NULL) <> (day_of_week IS NULL)) AND (end_time > start_time))),
    CONSTRAINT unavailable_slots_day_of_week_check CHECK (((day_of_week)::text = ANY ((ARRAY['MONDAY'::character varying, 'TUESDAY'::character varying, 'WEDNESDAY'::character varying, 'THURSDAY'::character varying, 'FRIDAY'::character varying, 'SATURDAY'::character varying, 'SUNDAY'::character varying])::text[]))),
    CONSTRAINT unavailable_slots_type_check CHECK (((type)::text = ANY ((ARRAY['BREAK'::character varying, 'BLOCKED'::character varying, 'TIME_OFF'::character varying])::text[])))
);

CREATE SEQUENCE public.unavailable_slots_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE TABLE public.users (
    id integer NOT NULL,
    is_deleted boolean NOT NULL,
    token_version integer NOT NULL,
    avatar_path character varying(255),
    email character varying(255) NOT NULL,
    first_name character varying(255) NOT NULL,
    last_name character varying(255) NOT NULL,
    password_hash character varying(255) NOT NULL,
    phone_number text,
    role character varying(255) NOT NULL,
    username character varying(255) NOT NULL,
    CONSTRAINT users_role_check CHECK (((role)::text = ANY ((ARRAY['ADMIN'::character varying, 'EMPLOYEE'::character varying, 'CLIENT'::character varying])::text[])))
);

CREATE SEQUENCE public.users_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

CREATE TABLE public.work_schedules (
    employee_id integer NOT NULL,
    end_time time(0) without time zone NOT NULL,
    id integer NOT NULL,
    start_time time(0) without time zone NOT NULL,
    day_of_week character varying(255) NOT NULL,
    CONSTRAINT work_schedules_check CHECK ((end_time > start_time)),
    CONSTRAINT work_schedules_day_of_week_check CHECK (((day_of_week)::text = ANY ((ARRAY['MONDAY'::character varying, 'TUESDAY'::character varying, 'WEDNESDAY'::character varying, 'THURSDAY'::character varying, 'FRIDAY'::character varying, 'SATURDAY'::character varying, 'SUNDAY'::character varying])::text[])))
);

CREATE SEQUENCE public.work_schedules_seq
    START WITH 1
    INCREMENT BY 50
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

--
-- Primary Keys & Unique Constraints
--

ALTER TABLE ONLY public.action_history
    ADD CONSTRAINT action_history_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.appointments
    ADD CONSTRAINT appointments_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.businesses
    ADD CONSTRAINT businesses_email_key UNIQUE (email);

ALTER TABLE ONLY public.businesses
    ADD CONSTRAINT businesses_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.businesses
    ADD CONSTRAINT businesses_slug_key UNIQUE (slug);

ALTER TABLE ONLY public.categories
    ADD CONSTRAINT categories_name_key UNIQUE (name);

ALTER TABLE ONLY public.categories
    ADD CONSTRAINT categories_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.employee_services
    ADD CONSTRAINT employee_services_pkey PRIMARY KEY (employee_id, service_id);

ALTER TABLE ONLY public.employees
    ADD CONSTRAINT employees_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.employees
    ADD CONSTRAINT employees_user_id_key UNIQUE (user_id);

ALTER TABLE ONLY public.notification_preferences
    ADD CONSTRAINT notification_preferences_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.notifications
    ADD CONSTRAINT notifications_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.preferred_businesses
    ADD CONSTRAINT preferred_businesses_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.refresh_tokens
    ADD CONSTRAINT refresh_tokens_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.refresh_tokens
    ADD CONSTRAINT refresh_tokens_token_id_key UNIQUE (token_id);

ALTER TABLE ONLY public.reviews
    ADD CONSTRAINT reviews_appointment_id_key UNIQUE (appointment_id);

ALTER TABLE ONLY public.reviews
    ADD CONSTRAINT reviews_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.service_types
    ADD CONSTRAINT service_types_name_key UNIQUE (name);

ALTER TABLE ONLY public.service_types
    ADD CONSTRAINT service_types_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.services
    ADD CONSTRAINT services_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.notification_preferences
    ADD CONSTRAINT uk_notification_preference UNIQUE (user_id, kind, channel);

ALTER TABLE ONLY public.preferred_businesses
    ADD CONSTRAINT uk_preferred_business_user_business UNIQUE (user_id, business_id);

ALTER TABLE ONLY public.unavailable_slots
    ADD CONSTRAINT unavailable_slots_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.users
    ADD CONSTRAINT users_email_key UNIQUE (email);

ALTER TABLE ONLY public.users
    ADD CONSTRAINT users_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.work_schedules
    ADD CONSTRAINT work_schedules_employee_id_day_of_week_key UNIQUE (employee_id, day_of_week);

ALTER TABLE ONLY public.work_schedules
    ADD CONSTRAINT work_schedules_pkey PRIMARY KEY (id);

--
-- Indexes
--

CREATE INDEX idx_action_history_actor ON public.action_history USING btree (actor_id, occurred_at);

CREATE INDEX idx_notifications_recipient ON public.notifications USING btree (recipient_id, created_at);

--
-- Foreign Keys
--

ALTER TABLE ONLY public.refresh_tokens
    ADD CONSTRAINT fk1lih5y2npsf8u5o3vhdb9y0os FOREIGN KEY (user_id) REFERENCES public.users(id);

ALTER TABLE ONLY public.employee_services
    ADD CONSTRAINT fk5fxstj7rhi7cfcqvb6kwdpuvi FOREIGN KEY (employee_id) REFERENCES public.employees(id);

ALTER TABLE ONLY public.appointments
    ADD CONSTRAINT fk5iltr7k9pows18hk8nc101vc1 FOREIGN KEY (service_id) REFERENCES public.services(id);

ALTER TABLE ONLY public.employees
    ADD CONSTRAINT fk69x3vjuy1t5p18a5llb8h2fjx FOREIGN KEY (user_id) REFERENCES public.users(id);

ALTER TABLE ONLY public.businesses
    ADD CONSTRAINT fk6ut8ysr3ho6adei9cgi099opu FOREIGN KEY (category_id) REFERENCES public.categories(id);

ALTER TABLE ONLY public.services
    ADD CONSTRAINT fk9htmf3b0pfrtfr35mduky2qrb FOREIGN KEY (service_type_id) REFERENCES public.service_types(id);

ALTER TABLE ONLY public.unavailable_slots
    ADD CONSTRAINT fka0km3v1peykiavjh24aig3nr8 FOREIGN KEY (employee_id) REFERENCES public.employees(id);

ALTER TABLE ONLY public.reviews
    ADD CONSTRAINT fkcgy7qjc1r99dp117y9en6lxye FOREIGN KEY (user_id) REFERENCES public.users(id);

ALTER TABLE ONLY public.businesses
    ADD CONSTRAINT fkdh1y7wew1fqwy531d5ojohod5 FOREIGN KEY (owner_id) REFERENCES public.users(id);

ALTER TABLE ONLY public.reviews
    ADD CONSTRAINT fkfhaj6kqx2pjpn6eambt0pa1nm FOREIGN KEY (appointment_id) REFERENCES public.appointments(id);

ALTER TABLE ONLY public.preferred_businesses
    ADD CONSTRAINT fkfkft3j6ltiu9l3aa1hkrd8jec FOREIGN KEY (business_id) REFERENCES public.businesses(id);

ALTER TABLE ONLY public.appointments
    ADD CONSTRAINT fkgdcpcx3yc2abu5oyb2078lc24 FOREIGN KEY (client_id) REFERENCES public.users(id);

ALTER TABLE ONLY public.service_types
    ADD CONSTRAINT fkgnc1ao1ec57lbj9yk5eum9n89 FOREIGN KEY (category_id) REFERENCES public.categories(id);

ALTER TABLE ONLY public.employee_services
    ADD CONSTRAINT fkir7yayn945jmuk1v6ssjx8b31 FOREIGN KEY (service_id) REFERENCES public.services(id);

ALTER TABLE ONLY public.preferred_businesses
    ADD CONSTRAINT fkl6vnpngoxmht1mwxayhfdfvnp FOREIGN KEY (user_id) REFERENCES public.users(id);

ALTER TABLE ONLY public.employees
    ADD CONSTRAINT fklswo30rjwvi9cyuu185iaql18 FOREIGN KEY (business_id) REFERENCES public.businesses(id);

ALTER TABLE ONLY public.work_schedules
    ADD CONSTRAINT fkm18l3ivofctt3xg8i44nwowsk FOREIGN KEY (employee_id) REFERENCES public.employees(id);

ALTER TABLE ONLY public.appointments
    ADD CONSTRAINT fkn9hov7hdkmkdpveiujpmq4sgh FOREIGN KEY (employee_id) REFERENCES public.employees(id);

ALTER TABLE ONLY public.services
    ADD CONSTRAINT fkryfh22ccvq43d77rj8d6nfrk8 FOREIGN KEY (business_id) REFERENCES public.businesses(id);

--rollback DROP TABLE IF EXISTS public.work_schedules CASCADE;
--rollback DROP TABLE IF EXISTS public.unavailable_slots CASCADE;
--rollback DROP TABLE IF EXISTS public.reviews CASCADE;
--rollback DROP TABLE IF EXISTS public.refresh_tokens CASCADE;
--rollback DROP TABLE IF EXISTS public.preferred_businesses CASCADE;
--rollback DROP TABLE IF EXISTS public.notifications CASCADE;
--rollback DROP TABLE IF EXISTS public.notification_preferences CASCADE;
--rollback DROP TABLE IF EXISTS public.employee_services CASCADE;
--rollback DROP TABLE IF EXISTS public.appointments CASCADE;
--rollback DROP TABLE IF EXISTS public.employees CASCADE;
--rollback DROP TABLE IF EXISTS public.services CASCADE;
--rollback DROP TABLE IF EXISTS public.service_types CASCADE;
--rollback DROP TABLE IF EXISTS public.businesses CASCADE;
--rollback DROP TABLE IF EXISTS public.categories CASCADE;
--rollback DROP TABLE IF EXISTS public.action_history CASCADE;
--rollback DROP TABLE IF EXISTS public.users CASCADE;
--rollback DROP SEQUENCE IF EXISTS public.work_schedules_seq;
--rollback DROP SEQUENCE IF EXISTS public.users_seq;
--rollback DROP SEQUENCE IF EXISTS public.unavailable_slots_seq;
--rollback DROP SEQUENCE IF EXISTS public.services_seq;
--rollback DROP SEQUENCE IF EXISTS public.reviews_seq;
--rollback DROP SEQUENCE IF EXISTS public.refresh_tokens_seq;
--rollback DROP SEQUENCE IF EXISTS public.preferred_businesses_seq;
--rollback DROP SEQUENCE IF EXISTS public.notifications_seq;
--rollback DROP SEQUENCE IF EXISTS public.notification_preferences_seq;
--rollback DROP SEQUENCE IF EXISTS public.employees_seq;
--rollback DROP SEQUENCE IF EXISTS public.categories_seq;
--rollback DROP SEQUENCE IF EXISTS public.businesses_seq;
--rollback DROP SEQUENCE IF EXISTS public.appointments_seq;
--rollback DROP SEQUENCE IF EXISTS public.action_history_seq;
--rollback DROP EXTENSION IF EXISTS unaccent;