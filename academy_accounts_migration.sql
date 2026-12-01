-- v1.3.4 additive migration; run as project owner after existing schema/migrations.
begin;
create table if not exists public.academy_settings (
 id integer primary key check(id=1), name text not null check(length(trim(name)) between 1 and 150),
 address text not null default '' check(length(address)<=1000), phone text not null default '' check(length(phone)<=100),
 email text not null default '' check(length(email)<=254), updated_at timestamptz not null default now()
);
insert into public.academy_settings(id,name) values(1,'INNOVA ACADEMY') on conflict(id) do nothing;
alter table public.academy_settings enable row level security;
revoke all on public.academy_settings from public,anon,authenticated;
grant select,update on public.academy_settings to authenticated;
drop policy if exists academy_settings_read on public.academy_settings;
create policy academy_settings_read on public.academy_settings for select to authenticated using(public.attendance_role() is not null);
drop policy if exists academy_settings_write on public.academy_settings;
create policy academy_settings_write on public.academy_settings for update to authenticated using(public.attendance_role()='admin') with check(public.attendance_role()='admin');
create or replace function public.save_academy_settings(p_name text,p_address text,p_phone text,p_email text) returns void language plpgsql security invoker set search_path='' as $$
begin
 if public.attendance_role() is distinct from 'admin' then raise exception 'Admin required'; end if;
 update public.academy_settings set name=trim(p_name),address=trim(p_address),phone=trim(p_phone),email=trim(p_email),updated_at=now() where id=1;
end $$;
revoke all on function public.save_academy_settings(text,text,text,text) from public,anon;
grant execute on function public.save_academy_settings(text,text,text,text) to authenticated;
-- Only active, unlinked directory records; no Auth users or passwords exposed.
create or replace function public.provision_candidates(p_role text) returns table(id uuid,name text,code text) language plpgsql stable security definer set search_path='' as $$
begin
 if public.attendance_role() is distinct from 'admin' then raise exception 'Admin required'; end if;
 return query
 select a.id,a.name,a.student_code from public.admissions a where p_role='student' and a.active and not exists(select 1 from public.attendance_accounts l where l.admission_id=a.id)
 union all select t.id,t.name,t.code from public.teachers t where p_role='teacher' and t.active and not exists(select 1 from public.attendance_accounts l where l.teacher_id=t.id)
 union all select g.id,g.name,g.code from public.guardians g where p_role='guardian' and g.active and not exists(select 1 from public.attendance_accounts l where l.guardian_id=g.id)
 order by 2,3;
end $$;
revoke all on function public.provision_candidates(text) from public,anon;
grant execute on function public.provision_candidates(text) to authenticated;
-- Server-only reads for Edge Function authorization and duplicate checking.
grant select on public.profiles,public.admissions,public.teachers,public.guardians,public.attendance_accounts to service_role;
-- Only server service role can commit a newly invited Auth identity and directory link.
-- Actor is supplied by the edge function after verifying the user's bearer token.
create or replace function public.commit_invited_account(p_actor uuid,p_user uuid,p_role text,p_record uuid) returns void language plpgsql security definer set search_path='' as $$
declare v_name text;
begin
 if not exists(select 1 from public.profiles where id=p_actor and role='admin' and active for share) then raise exception 'Admin required'; end if;
 case p_role
 when 'student' then select name into v_name from public.admissions where id=p_record and active for update;
 when 'teacher' then select name into v_name from public.teachers where id=p_record and active for update;
 when 'guardian' then select name into v_name from public.guardians where id=p_record and active for update;
 else raise exception 'Invalid role'; end case;
 if v_name is null then raise exception 'Directory record unavailable'; end if;
 insert into public.profiles(id,role,active,display_name) values(p_user,p_role,true,v_name);
 insert into public.attendance_accounts(profile_id,admission_id,teacher_id,guardian_id) values(p_user,case when p_role='student' then p_record end,case when p_role='teacher' then p_record end,case when p_role='guardian' then p_record end);
end $$;
revoke all on function public.commit_invited_account(uuid,uuid,text,uuid) from public,anon,authenticated;
grant execute on function public.commit_invited_account(uuid,uuid,text,uuid) to service_role;
commit;
