begin;
create table if not exists public.study_files(id uuid primary key default gen_random_uuid(),batch_id uuid not null references public.academic_batches(id),subject_id uuid not null references public.academic_subjects(id),title text not null check(length(title) between 1 and 200),mime text not null check(mime in ('application/pdf','image/jpeg','image/png')),author uuid not null default auth.uid(),created_at timestamptz not null default now());
alter table public.study_files enable row level security;
revoke all on public.study_files from anon,authenticated;
grant select,insert on public.study_files to authenticated;
create policy study_read on public.study_files for select to authenticated using (public.classroom_read(batch_id));
create policy study_insert on public.study_files for insert to authenticated with check (author=auth.uid() and coalesce(public.exam_staff(batch_id,subject_id),false) and public.classroom_read(batch_id));
insert into storage.buckets(id,name,public,file_size_limit,allowed_mime_types) values('study-materials','study-materials',false,10485760,array['application/pdf','image/jpeg','image/png']) on conflict(id) do nothing;
create policy study_object_read on storage.objects for select to authenticated using(bucket_id='study-materials' and exists(select 1 from public.study_files f where f.id::text=name and public.classroom_read(f.batch_id)));
create policy study_object_insert on storage.objects for insert to authenticated with check(bucket_id='study-materials' and exists(select 1 from public.study_files f where f.id::text=name and f.author=auth.uid() and public.exam_staff(f.batch_id,f.subject_id) and public.classroom_read(f.batch_id)));
create or replace function public.study_list() returns table(id uuid,title text,mime text,batch text,subject text) language sql stable security definer set search_path='' as $$ select f.id,f.title,f.mime,b.name,s.name from public.study_files f join public.academic_batches b on b.id=f.batch_id join public.academic_subjects s on s.id=f.subject_id where public.classroom_read(f.batch_id) and exists(select 1 from storage.objects o where o.bucket_id='study-materials' and o.name=f.id::text) order by f.created_at desc limit 200 $$;
revoke all on function public.study_list() from public,anon;
grant execute on function public.study_list() to authenticated;
commit;

-- Policy helper permissions: required for authenticated RLS evaluation.
revoke execute on function public.attendance_role(), public.classroom_read(uuid), public.exam_staff(uuid,uuid) from public, anon;
grant execute on function public.attendance_role(), public.classroom_read(uuid), public.exam_staff(uuid,uuid) to authenticated;
