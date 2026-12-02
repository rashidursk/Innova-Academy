begin;
create or replace function public.study_publish_note(p_batch uuid,p_subject uuid,p_title text,p_body text) returns uuid language plpgsql security definer set search_path='' as $$
declare v_id uuid;
begin
 if not coalesce(public.exam_staff(p_batch,p_subject),false) or not coalesce(public.classroom_read(p_batch),false) or not coalesce(public.can_mark(p_batch),false) then raise exception 'Not allowed' using errcode='42501'; end if;
 if p_title is null or p_body is null or char_length(btrim(p_title)) not between 1 and 180 or char_length(btrim(p_body)) not between 1 and 20000 then raise exception 'Invalid note'; end if;
 insert into public.classroom_posts(batch_id,subject_id,kind,title,body,deadline,author) values(p_batch,p_subject,'Study materials',btrim(p_title),btrim(p_body),null,auth.uid()) returning id into v_id;
 return v_id;
end $$;
revoke all on function public.study_publish_note(uuid,uuid,text,text) from public,anon;
grant execute on function public.study_publish_note(uuid,uuid,text,text) to authenticated;
commit;
