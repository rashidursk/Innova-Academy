begin;
insert into storage.buckets(id,name,public,file_size_limit,allowed_mime_types) values('homework-files','homework-files',false,10485760,array['application/pdf','image/jpeg','image/png']) on conflict(id) do update set public=false,file_size_limit=10485760,allowed_mime_types=excluded.allowed_mime_types;
create or replace function public.homework_file_allowed(p_name text,p_write boolean) returns boolean language sql stable security definer set search_path='' as $$
 select exists(select 1 from public.classroom_posts p where p.id::text=split_part(p_name,'/',1) and p.kind='Homework' and public.classroom_read(p.batch_id) and split_part(p_name,'/',3) ~ '^[0-9a-f-]{36}\.(pdf|jpg|png)$' and array_length(string_to_array(p_name,'/'),1)=3 and (
 (split_part(p_name,'/',2)='assignment' and (not p_write or public.can_mark(p.batch_id))) or
 exists(select 1 from public.batch_students bs where bs.batch_id=p.batch_id and bs.admission_id::text=split_part(p_name,'/',2) and ((not p_write and (public.can_mark(p.batch_id) or public.classroom_child(bs.admission_id))) or (p_write and public.attendance_role()='student' and public.classroom_child(bs.admission_id) and p.deadline >= (now() at time zone 'Asia/Kolkata')::date))) ))
$$;
revoke all on function public.homework_file_allowed(text,boolean) from public,anon;
grant execute on function public.homework_file_allowed(text,boolean) to authenticated;
drop policy if exists homework_file_read on storage.objects;
create policy homework_file_read on storage.objects for select to authenticated using(bucket_id='homework-files' and public.homework_file_allowed(name,false));
drop policy if exists homework_file_insert on storage.objects;
create policy homework_file_insert on storage.objects for insert to authenticated with check(bucket_id='homework-files' and public.homework_file_allowed(name,true));
create or replace function public.homework_file_list(p_post uuid,p_owner text) returns jsonb language sql stable security definer set search_path='' as $$ select coalesce(jsonb_agg(o.name order by o.created_at desc),'[]'::jsonb) from storage.objects o where o.bucket_id='homework-files' and split_part(o.name,'/',1)=p_post::text and split_part(o.name,'/',2)=p_owner and public.homework_file_allowed(o.name,false) $$;
revoke all on function public.homework_file_list(uuid,text) from public,anon;
grant execute on function public.homework_file_list(uuid,text) to authenticated;
commit;
