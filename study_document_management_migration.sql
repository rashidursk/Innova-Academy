begin;
create or replace function public.study_can_manage(p_id uuid) returns boolean language sql stable security definer set search_path='' as $$ select exists(select 1 from public.study_files f where f.id=p_id and public.classroom_read(f.batch_id) and public.exam_staff(f.batch_id,f.subject_id) and (public.attendance_role()='admin' or f.author=auth.uid())) $$;
revoke all on function public.study_can_manage(uuid) from public,anon;
grant execute on function public.study_can_manage(uuid) to authenticated;
create or replace function public.study_document_rename(p_id uuid,p_title text) returns void language plpgsql security definer set search_path='' as $$ begin
 if p_title is null or length(btrim(p_title)) not between 1 and 200 then raise exception 'Invalid title'; end if;
 update public.study_files set title=btrim(p_title) where id=p_id and public.study_can_manage(p_id);
 if not found then raise exception 'Not allowed' using errcode='42501'; end if;
end $$;
create or replace function public.study_document_cleanup(p_id uuid) returns void language plpgsql security definer set search_path='' as $$ begin
 delete from public.study_files f where f.id=p_id and public.study_can_manage(p_id) and not exists(select 1 from storage.objects o where o.bucket_id='study-materials' and o.name=f.id::text);
 if not found then raise exception 'Not allowed or object still exists'; end if;
end $$;
revoke all on function public.study_document_rename(uuid,text),public.study_document_cleanup(uuid) from public,anon;
grant execute on function public.study_document_rename(uuid,text),public.study_document_cleanup(uuid) to authenticated;
drop policy if exists study_object_delete on storage.objects;
create policy study_object_delete on storage.objects for delete to authenticated using(bucket_id='study-materials' and exists(select 1 from public.study_files f where f.id::text=name and public.study_can_manage(f.id)));
create or replace function public.study_manageable_ids() returns setof uuid language sql stable security definer set search_path='' as $$ select f.id from public.study_files f where public.study_can_manage(f.id) $$;
revoke all on function public.study_manageable_ids() from public,anon;
grant execute on function public.study_manageable_ids() to authenticated;
commit;
