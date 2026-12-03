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

begin;
alter table public.mcq_exams add column if not exists negative_mark numeric(4,3) not null default 0 check(negative_mark between 0 and 1);
create or replace function public.mcq_create_scored(p_batch uuid,p_subject uuid,p_title text,p_starts timestamptz,p_ends timestamptz,p_penalty numeric) returns void language plpgsql security definer set search_path='' as $$ begin
if not coalesce(public.exam_staff(p_batch,p_subject),false) or p_starts<=now() or p_penalty is null or p_penalty not between 0 and 1 then raise exception 'Not allowed or invalid schedule'; end if;
insert into public.mcq_exams(batch_id,subject_id,title,starts,ends,negative_mark) values(p_batch,p_subject,p_title,p_starts,p_ends,p_penalty); end $$;
create or replace function public.mcq_list() returns jsonb language sql stable security definer set search_path='' as $$ select coalesce(jsonb_agg(jsonb_build_object('id',e.id,'title',e.title,'batch',b.name,'subject',s.name,'starts',e.starts,'ends',e.ends,'negative_mark',e.negative_mark,'approved',e.approved,'published',e.published,'staff',public.exam_staff(e.batch_id,e.subject_id),'questions',(select count(*) from public.mcq_questions q where q.exam_id=e.id),'bank',case when public.exam_staff(e.batch_id,e.subject_id) and not e.approved then (select jsonb_agg(jsonb_build_object('id',q.id,'question',q.question)) from public.mcq_bank q where q.subject_id=e.subject_id) end,'results',case when e.published or public.exam_staff(e.batch_id,e.subject_id) then (select jsonb_agg(jsonb_build_object('name',a.name,'correct',(select count(*) from public.mcq_answers x join public.mcq_bank q on q.id=x.question_id where x.exam_id=e.id and x.student_id=a.id and x.choice=q.correct),'incorrect',(select count(*) from public.mcq_answers x join public.mcq_bank q on q.id=x.question_id where x.exam_id=e.id and x.student_id=a.id and x.choice<>q.correct),'score',greatest(0,(select count(*) from public.mcq_answers x join public.mcq_bank q on q.id=x.question_id where x.exam_id=e.id and x.student_id=a.id and x.choice=q.correct)-e.negative_mark*(select count(*) from public.mcq_answers x join public.mcq_bank q on q.id=x.question_id where x.exam_id=e.id and x.student_id=a.id and x.choice<>q.correct)))) from public.mcq_attempts t join public.admissions a on a.id=t.student_id where t.exam_id=e.id and (t.submitted or now()>=e.ends) and (public.exam_staff(e.batch_id,e.subject_id) or public.classroom_child(a.id))) end) order by e.starts desc),'[]'::jsonb) from public.mcq_exams e join public.academic_batches b on b.id=e.batch_id join public.academic_subjects s on s.id=e.subject_id where public.exam_staff(e.batch_id,e.subject_id) or (e.approved and public.attendance_role()='student' and public.classroom_read(e.batch_id)) or (e.published and public.attendance_role()='guardian' and public.classroom_read(e.batch_id)) $$;
revoke all on function public.mcq_create_scored(uuid,uuid,text,timestamptz,timestamptz,numeric) from public,anon;
grant execute on function public.mcq_create_scored(uuid,uuid,text,timestamptz,timestamptz,numeric) to authenticated;
commit;

begin;
create or replace function public.mcq_list() returns jsonb language sql stable security definer set search_path='' as $$ select coalesce(jsonb_agg(jsonb_build_object('id',e.id,'title',e.title,'batch',b.name,'subject',s.name,'starts',e.starts,'ends',e.ends,'negative_mark',e.negative_mark,'approved',e.approved,'published',e.published,'staff',public.exam_staff(e.batch_id,e.subject_id),'questions',(select count(*) from public.mcq_questions q where q.exam_id=e.id),'bank',case when public.exam_staff(e.batch_id,e.subject_id) and not e.approved then (select jsonb_agg(jsonb_build_object('id',q.id,'question',q.question)) from public.mcq_bank q where q.subject_id=e.subject_id) end,'results',case when e.published or public.exam_staff(e.batch_id,e.subject_id) then (select jsonb_agg(jsonb_build_object('student_id',a.id,'name',a.name,'correct',(select count(*) from public.mcq_answers x join public.mcq_bank q on q.id=x.question_id where x.exam_id=e.id and x.student_id=a.id and x.choice=q.correct),'incorrect',(select count(*) from public.mcq_answers x join public.mcq_bank q on q.id=x.question_id where x.exam_id=e.id and x.student_id=a.id and x.choice<>q.correct),'score',greatest(0,(select count(*) from public.mcq_answers x join public.mcq_bank q on q.id=x.question_id where x.exam_id=e.id and x.student_id=a.id and x.choice=q.correct)-e.negative_mark*(select count(*) from public.mcq_answers x join public.mcq_bank q on q.id=x.question_id where x.exam_id=e.id and x.student_id=a.id and x.choice<>q.correct)))) from public.mcq_attempts t join public.admissions a on a.id=t.student_id where t.exam_id=e.id and (t.submitted or now()>=e.ends) and (public.exam_staff(e.batch_id,e.subject_id) or public.classroom_child(a.id))) end) order by e.starts desc),'[]'::jsonb) from public.mcq_exams e join public.academic_batches b on b.id=e.batch_id join public.academic_subjects s on s.id=e.subject_id where public.exam_staff(e.batch_id,e.subject_id) or (e.approved and public.attendance_role()='student' and public.classroom_read(e.batch_id)) or (e.published and public.attendance_role()='guardian' and public.classroom_read(e.batch_id)) $$;
revoke all on function public.mcq_list() from public,anon;
grant execute on function public.mcq_list() to authenticated;
commit;
begin;
create or replace function public.session_promotion_roster(p_batch uuid) returns table(id uuid,name text) language plpgsql security definer set search_path='' as $$ begin
 if public.attendance_role() is distinct from 'admin' then raise exception 'Admin required'; end if;
 return query select a.id,a.name from public.batch_students s join public.admissions a on a.id=s.admission_id where s.batch_id=p_batch and a.active order by a.name,a.id;
end $$;
create or replace function public.session_promote(p_source uuid,p_target uuid,p_students uuid[]) returns integer language plpgsql security definer set search_path='' as $$
declare src public.academic_batches; dst public.academic_batches; added integer; needed integer;
begin
 if public.attendance_role() is distinct from 'admin' then raise exception 'Admin required'; end if;
 if p_source=p_target or coalesce(cardinality(p_students),0)=0 then raise exception 'Invalid selection'; end if;
 lock table public.batch_students in share row exclusive mode;
 select * into src from public.academic_batches where id=p_source;
 select * into dst from public.academic_batches where id=p_target for update;
 if src.id is null or dst.id is null or not dst.active or src.session=dst.session then raise exception 'Choose an active batch in another session'; end if;
 if exists(select 1 from unnest(p_students) x(id) where not exists(select 1 from public.batch_students s join public.admissions a on a.id=s.admission_id and a.active where s.batch_id=p_source and s.admission_id=x.id)) then raise exception 'Invalid student'; end if;
 select count(distinct x.id) into needed from unnest(p_students) x(id) where not exists(select 1 from public.batch_students s where s.batch_id=p_target and s.admission_id=x.id);
 if needed+(select count(*) from public.batch_students where batch_id=p_target)>dst.capacity then raise exception 'Target capacity exceeded'; end if;
 insert into public.batch_students(batch_id,admission_id) select p_target,x.id from unnest(p_students) x(id) on conflict do nothing;
 get diagnostics added=row_count; return added;
end $$;
revoke all on function public.session_promotion_roster(uuid),public.session_promote(uuid,uuid,uuid[]) from public,anon;
grant execute on function public.session_promotion_roster(uuid),public.session_promote(uuid,uuid,uuid[]) to authenticated;
commit;


-- v2.1.5: preserve policy helper permissions and service-only provisioning.
begin;
revoke execute on function public.attendance_role(), public.classroom_read(uuid), public.exam_staff(uuid,uuid) from public, anon;
grant execute on function public.attendance_role(), public.classroom_read(uuid), public.exam_staff(uuid,uuid) to authenticated;
revoke all on function public.commit_invited_account(uuid,uuid,text,uuid) from public,anon,authenticated;
grant execute on function public.commit_invited_account(uuid,uuid,text,uuid) to service_role;
update storage.buckets set public=false where id in ('study-materials','homework-files');
commit;
