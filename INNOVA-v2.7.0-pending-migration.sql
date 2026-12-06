-- INNOVA v2.7.0 pending migration; requires v2.6.1 personal profiles and earlier migrations.
begin;
-- profile_photos_migration.sql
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

-- profile_documents_migration.sql
insert into storage.buckets(id,name,public,file_size_limit,allowed_mime_types)
values('profile-documents','profile-documents',false,10485760,array['application/pdf','image/jpeg','image/png'])
on conflict(id) do update set public=false,file_size_limit=10485760,allowed_mime_types=excluded.allowed_mime_types;
drop policy if exists innova_profile_docs_guard on storage.objects;
create policy innova_profile_docs_guard on storage.objects as restrictive for all to authenticated
using(case when bucket_id='profile-documents' then public.attendance_role() is not distinct from 'admin' else true end)
with check(case when bucket_id='profile-documents' then public.attendance_role() is not distinct from 'admin' else true end);
drop policy if exists innova_profile_docs_anon on storage.objects;
create policy innova_profile_docs_anon on storage.objects as restrictive for all to anon using(bucket_id<>'profile-documents') with check(bucket_id<>'profile-documents');
drop policy if exists innova_profile_docs_admin on storage.objects;
create policy innova_profile_docs_admin on storage.objects for all to authenticated
using(bucket_id='profile-documents' and public.attendance_role()='admin')
with check(bucket_id='profile-documents' and public.attendance_role()='admin' and name ~ '^(student|teacher)/[0-9a-f-]{36}/(certificate|identity|academic|other)-[0-9a-f-]{36}\.(pdf|jpg|png)$');

-- profile_security_migration.sql
-- Deny unrelated permissive policies from granting non-admin access or malformed writes.
revoke all on public.student_personal_details,public.teacher_personal_details from public,anon,authenticated;
alter table public.student_personal_details enable row level security;
alter table public.teacher_personal_details enable row level security;
revoke execute on function public.admin_personal_details(text,uuid,jsonb) from public,anon;
grant execute on function public.admin_personal_details(text,uuid,jsonb) to authenticated;
drop policy if exists innova_profile_photo_admin_guard on storage.objects;
create policy innova_profile_photo_admin_guard on storage.objects as restrictive for all to authenticated
using(case when bucket_id='profile-photos' then public.attendance_role() is not distinct from 'admin' else true end)
with check(case when bucket_id='profile-photos' then public.attendance_role() is not distinct from 'admin' and name ~ '^(student|teacher)/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\.jpg$' else true end);
drop policy if exists innova_profile_docs_guard on storage.objects;
create policy innova_profile_docs_guard on storage.objects as restrictive for all to authenticated
using(case when bucket_id='profile-documents' then public.attendance_role() is not distinct from 'admin' else true end)
with check(case when bucket_id='profile-documents' then public.attendance_role() is not distinct from 'admin' and name ~ '^(student|teacher)/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/(certificate|identity|academic|other)-[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\.(pdf|jpg|png)$' else true end);
update storage.buckets set public=false where id in ('profile-photos','profile-documents');
commit;
