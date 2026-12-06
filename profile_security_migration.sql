begin;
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
