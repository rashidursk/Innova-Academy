begin;
alter table public.classroom_submissions add column if not exists marks integer check(marks between 0 and 100);
create or replace function public.classroom_list(p_kind text) returns table(id uuid,title text,body text,batch text,subject text,deadline date,submissions jsonb) language sql stable security definer set search_path='' as $$ select p.id,p.title,p.body,b.name,s.name,p.deadline,coalesce((select jsonb_agg(jsonb_build_object('student_id',a.id,'name',a.name,'answer',r.answer,'feedback',r.feedback,'marks',r.marks,'submitted_at',r.submitted_at)) from public.batch_students bs join public.admissions a on a.id=bs.admission_id and a.active left join public.classroom_submissions r on r.post_id=p.id and r.student_id=a.id where bs.batch_id=p.batch_id and (public.can_mark(p.batch_id) or public.classroom_child(a.id))),'[]'::jsonb) from public.classroom_posts p join public.academic_batches b on b.id=p.batch_id join public.academic_subjects s on s.id=p.subject_id where p.kind=p_kind and public.classroom_read(p.batch_id) order by p.created_at desc limit 200 $$;
create or replace function public.classroom_submit(p_post uuid,p_answer text) returns void language plpgsql security definer set search_path='' as $$ declare sid uuid; begin if public.attendance_role() is distinct from 'student' then raise exception 'Student required'; end if; select a.admission_id into sid from public.attendance_accounts a where a.profile_id=auth.uid(); if sid is null or not public.classroom_child(sid) or not exists(select 1 from public.classroom_posts p join public.batch_students bs on bs.batch_id=p.batch_id and bs.admission_id=sid where p.id=p_post and p.kind='Homework' and p.deadline >= (now() at time zone 'Asia/Kolkata')::date and public.classroom_read(p.batch_id)) then raise exception 'Not allowed or deadline passed'; end if; insert into public.classroom_submissions(post_id,student_id,answer) values(p_post,sid,p_answer) on conflict(post_id,student_id) do update set answer=excluded.answer,submitted_at=now(),feedback=null,marks=null; end $$;
create or replace function public.classroom_evaluate(p_post uuid,p_student uuid,p_feedback text,p_marks integer) returns void language plpgsql security definer set search_path='' as $$ begin if p_marks is null or p_marks not between 0 and 100 then raise exception 'Invalid marks'; end if; if not exists(select 1 from public.classroom_posts p where p.id=p_post and p.kind='Homework' and public.can_mark(p.batch_id) and public.classroom_read(p.batch_id)) then raise exception 'Not allowed'; end if; update public.classroom_submissions set feedback=left(p_feedback,4000),marks=p_marks where post_id=p_post and student_id=p_student; if not found then raise exception 'No submission'; end if; end $$;
create or replace function public.classroom_review(p_post uuid,p_student uuid,p_feedback text) returns void language plpgsql security definer set search_path='' as $$ begin if not exists(select 1 from public.classroom_posts p where p.id=p_post and public.can_mark(p.batch_id) and public.classroom_read(p.batch_id)) then raise exception 'Not allowed'; end if; update public.classroom_submissions set feedback=left(p_feedback,4000),marks=null where post_id=p_post and student_id=p_student; if not found then raise exception 'No submission'; end if; end $$;
revoke all on function public.classroom_evaluate(uuid,uuid,text,integer) from public,anon;
grant execute on function public.classroom_evaluate(uuid,uuid,text,integer) to authenticated;
commit;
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

begin;
drop policy if exists homework_file_delete on storage.objects;
create policy homework_file_delete on storage.objects for delete to authenticated using(bucket_id='homework-files' and public.homework_file_allowed(name,true));
commit;
