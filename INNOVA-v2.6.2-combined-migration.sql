begin;
create table if not exists public.student_personal_details (
 admission_id uuid primary key references public.admissions(id) on delete cascade,
 details jsonb not null default '{}'::jsonb check(jsonb_typeof(details)='object' and octet_length(details::text)<=20000)
);
create table if not exists public.teacher_personal_details (
 teacher_id uuid primary key references public.teachers(id) on delete cascade,
 details jsonb not null default '{}'::jsonb check(jsonb_typeof(details)='object' and octet_length(details::text)<=20000)
);
alter table public.student_personal_details enable row level security;
alter table public.teacher_personal_details enable row level security;
revoke all on public.student_personal_details, public.teacher_personal_details from public,anon,authenticated;
create or replace function public.admin_personal_details(p_kind text,p_id uuid,p_data jsonb default null) returns jsonb
language plpgsql security definer set search_path='' as $$
declare result jsonb; allowed text[]; k text; v jsonb;
begin
 if public.attendance_role() is distinct from 'admin' then raise exception 'Admin required' using errcode='42501'; end if;
 if p_kind='student' then
  allowed:=array['dob','gender','email','emergency_contact','present_address','permanent_address','father_name','mother_name','school_name','roll_number','academic_session'];
 elsif p_kind='teacher' then
  allowed:=array['dob','gender','email','emergency_contact','present_address','permanent_address','qualification','experience','specialization','joining_date'];
 else raise exception 'Invalid profile type'; end if;
 if p_data is not null then
  if jsonb_typeof(p_data)<>'object' then raise exception 'Invalid details'; end if;
  for k,v in select * from jsonb_each(p_data) loop
   if not (k=any(allowed)) or jsonb_typeof(v)<>'string' or length(v#>>'{}')>1000 then raise exception 'Invalid field'; end if;
   if k in ('dob','joining_date') and v#>>'{}'<>'' then
    if (v#>>'{}') !~ '^\d{4}-\d{2}-\d{2}$' then raise exception 'Invalid date'; end if;
    perform (v#>>'{}')::date;
   end if;
  end loop;
 end if;
 if p_kind='student' then
  if not exists(select 1 from public.admissions where id=p_id) then raise exception 'Student not found'; end if;
  if p_data is not null then insert into public.student_personal_details(admission_id,details) values(p_id,p_data) on conflict(admission_id) do update set details=public.student_personal_details.details || excluded.details; end if;
  select details into result from public.student_personal_details where admission_id=p_id;
 else
  if not exists(select 1 from public.teachers where id=p_id) then raise exception 'Teacher not found'; end if;
  if p_data is not null then insert into public.teacher_personal_details(teacher_id,details) values(p_id,p_data) on conflict(teacher_id) do update set details=public.teacher_personal_details.details || excluded.details; end if;
  select details into result from public.teacher_personal_details where teacher_id=p_id;
 end if;
 return coalesce(result,'{}'::jsonb);
end $$;
revoke all on function public.admin_personal_details(text,uuid,jsonb) from public,anon,authenticated;
grant execute on function public.admin_personal_details(text,uuid,jsonb) to authenticated;
insert into storage.buckets(id,name,public,file_size_limit,allowed_mime_types)
values('profile-photos','profile-photos',false,2097152,array['image/jpeg'])
on conflict(id) do update set public=false,file_size_limit=2097152,allowed_mime_types=array['image/jpeg'];
-- Restrictive policies prevent an unrelated permissive storage policy from exposing this bucket.
drop policy if exists innova_profile_photo_admin_guard on storage.objects;
create policy innova_profile_photo_admin_guard on storage.objects as restrictive for all to authenticated
using(case when bucket_id='profile-photos' then public.attendance_role()='admin' else true end)
with check(case when bucket_id='profile-photos' then public.attendance_role()='admin' else true end);
drop policy if exists innova_profile_photo_anon_guard on storage.objects;
create policy innova_profile_photo_anon_guard on storage.objects as restrictive for all to anon
using(bucket_id<>'profile-photos') with check(bucket_id<>'profile-photos');
drop policy if exists innova_profile_photo_admin on storage.objects;
create policy innova_profile_photo_admin on storage.objects for all to authenticated
using(bucket_id='profile-photos' and public.attendance_role()='admin')
with check(bucket_id='profile-photos' and public.attendance_role()='admin' and name ~ '^(student|teacher)/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\.jpg$');
commit;
