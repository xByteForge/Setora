--liquibase formatted sql

--changeset setora:006-business-owners-admin
--comment: ADMIN means business owner, so every user who owns a business becomes ADMIN.

UPDATE public.users
SET role = 'ADMIN'
WHERE role <> 'ADMIN'
  AND id IN (SELECT owner_id FROM public.businesses);

--rollback SELECT 1;
