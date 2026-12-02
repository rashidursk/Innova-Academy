begin;
create or replace function public.study_note_edit(p_id uuid,p_title text,p_body text) returns void language plpgsql security definer set search_path='' as $$
begin
 if p_title is null or p_body is null or char_length(btrim(p_title)) not between 1 and 200 or char_length(btrim(p_body)) not between 1 and 20000 then raise exception 'Invalid note'; end if;
 update public.classroom_posts p set title=btrim(p_title),body=btrim(p_body) where p.id=p_id and p.kind='Study materials' and public.classroom_read(p.batch_id) and public.exam_staff(p.batch_id,p.subject_id) and (public.attendance_role()='admin' or p.author=auth.uid());
 if not found then raise exception 'Not allowed' using errcode='42501'; end if;
end $$;
create or replace function public.study_note_delete(p_id uuid) returns void language plpgsql security definer set search_path='' as $$
begin
 delete from public.classroom_posts p where p.id=p_id and p.kind='Study materials' and public.classroom_read(p.batch_id) and public.exam_staff(p.batch_id,p.subject_id) and (public.attendance_role()='admin' or p.author=auth.uid());
 if not found then raise exception 'Not allowed' using errcode='42501'; end if;
end $$;
revoke all on function public.study_note_edit(uuid,text,text),public.study_note_delete(uuid) from public,anon;
grant execute on function public.study_note_edit(uuid,text,text),public.study_note_delete(uuid) to authenticated;
commit;
