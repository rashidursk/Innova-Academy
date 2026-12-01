-- MANUAL OWNER-ONLY SETUP. Do not run until the placeholder is replaced.
-- In Supabase Dashboard -> Authentication -> Users, create/confirm your own admin user.
-- Disable public signups. Copy its Auth UUID and replace the placeholder below.
-- This is deliberately NOT an API/RPC or an unauthenticated first-user-wins flow.
begin;
lock table public.profiles in share row exclusive mode;
do $$
declare admin_id uuid := 'REPLACE_WITH_ADMIN_AUTH_UUID'::uuid;
begin
 if exists(select 1 from public.profiles where role='admin') then raise exception 'Admin already exists; use owner-managed recovery, not bootstrap'; end if;
 if not exists(select 1 from auth.users where id=admin_id and email_confirmed_at is not null) then raise exception 'Create and confirm the Auth user first'; end if;
 insert into public.profiles(id,role,active,display_name) values(admin_id,'admin',true,'Administrator');
end $$;
commit;
