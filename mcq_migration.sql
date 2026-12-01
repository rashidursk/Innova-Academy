-- Apply after v1.1.4. Additive migration.
begin;
create table if not exists public.mcq_exams(id uuid primary key default gen_random_uuid(), batch_id uuid not null references public.academic_batches(id), subject_id uuid not null references public.academic_subjects(id), title text not null check(length(title) between 1 and 200), starts timestamptz not null, ends timestamptz not null, approved boolean not null default false, published boolean not null default false, check(starts<ends));
create table if not exists public.mcq_bank(id uuid primary key default gen_random_uuid(), subject_id uuid not null references public.academic_subjects(id), question text not null, options text[] not null check(cardinality(options)=4), correct integer not null check(correct between 0 and 3));
create table if not exists public.mcq_questions(exam_id uuid references public.mcq_exams(id), question_id uuid references public.mcq_bank(id), primary key(exam_id,question_id));
create table if not exists public.mcq_attempts(exam_id uuid references public.mcq_exams(id), student_id uuid references public.admissions(id), submitted boolean not null default false, primary key(exam_id,student_id));
create table if not exists public.mcq_answers(exam_id uuid, student_id uuid, question_id uuid, choice integer not null check(choice between 0 and 3), primary key(exam_id,student_id,question_id), foreign key(exam_id,student_id) references public.mcq_attempts, foreign key(exam_id,question_id) references public.mcq_questions);
alter table public.mcq_exams enable row level security;
alter table public.mcq_bank enable row level security;
alter table public.mcq_questions enable row level security;
alter table public.mcq_attempts enable row level security;
alter table public.mcq_answers enable row level security;
revoke all on public.mcq_exams,public.mcq_bank,public.mcq_questions,public.mcq_attempts,public.mcq_answers from public,anon,authenticated;
create or replace function public.mcq_create(p_batch uuid,p_subject uuid,p_title text,p_starts timestamptz,p_ends timestamptz) returns void language plpgsql security definer set search_path='' as $$ begin
if not coalesce(public.exam_staff(p_batch,p_subject),false) or p_starts<=now() then raise exception 'Not allowed or invalid schedule'; end if;
insert into public.mcq_exams(batch_id,subject_id,title,starts,ends) values(p_batch,p_subject,p_title,p_starts,p_ends); end $$;
create or replace function public.mcq_manage(p_exam uuid,p_action text,p_question text default null,p_options text[] default null,p_correct integer default null,p_bank uuid default null) returns void language plpgsql security definer set search_path='' as $$ declare e public.mcq_exams; q uuid; begin
select * into e from public.mcq_exams where id=p_exam for update;
if not found or not coalesce(public.exam_staff(e.batch_id,e.subject_id),false) then raise exception 'Not allowed'; end if;
if p_action='publish' and public.attendance_role()='admin' and e.approved and now()>=e.ends then update public.mcq_exams set published=true where id=e.id;
elsif p_action='approve' and public.attendance_role()='admin' and now()<e.starts and exists(select 1 from public.mcq_questions where exam_id=e.id) then update public.mcq_exams set approved=true where id=e.id;
elsif not e.approved and now()<e.starts and p_action='add' then
if length(trim(p_question))=0 or exists(select 1 from unnest(p_options) x where x is null or length(trim(x))=0) then raise exception 'Empty question or option'; end if;
insert into public.mcq_bank(subject_id,question,options,correct) values(e.subject_id,p_question,p_options,p_correct) returning id into q; insert into public.mcq_questions values(e.id,q);
elsif not e.approved and now()<e.starts and p_action='reuse' and exists(select 1 from public.mcq_bank where id=p_bank and subject_id=e.subject_id) then insert into public.mcq_questions values(e.id,p_bank) on conflict do nothing;
else raise exception 'Invalid action'; end if; end $$;
create or replace function public.mcq_list() returns jsonb language sql stable security definer set search_path='' as $$ select coalesce(jsonb_agg(jsonb_build_object('id',e.id,'title',e.title,'batch',b.name,'subject',s.name,'starts',e.starts,'ends',e.ends,'approved',e.approved,'published',e.published,'staff',public.exam_staff(e.batch_id,e.subject_id),'questions',(select count(*) from public.mcq_questions q where q.exam_id=e.id),'bank',case when public.exam_staff(e.batch_id,e.subject_id) and not e.approved then (select jsonb_agg(jsonb_build_object('id',q.id,'question',q.question)) from public.mcq_bank q where q.subject_id=e.subject_id) end,'results',case when e.published or public.exam_staff(e.batch_id,e.subject_id) then (select jsonb_agg(jsonb_build_object('name',a.name,'score',(select count(*) from public.mcq_answers x join public.mcq_bank q on q.id=x.question_id where x.exam_id=e.id and x.student_id=a.id and x.choice=q.correct))) from public.mcq_attempts t join public.admissions a on a.id=t.student_id where t.exam_id=e.id and (t.submitted or now()>=e.ends) and (public.exam_staff(e.batch_id,e.subject_id) or public.classroom_child(a.id))) end) order by e.starts desc),'[]'::jsonb) from public.mcq_exams e join public.academic_batches b on b.id=e.batch_id join public.academic_subjects s on s.id=e.subject_id where public.exam_staff(e.batch_id,e.subject_id) or (e.approved and public.attendance_role()='student' and public.classroom_read(e.batch_id)) or (e.published and public.attendance_role()='guardian' and public.classroom_read(e.batch_id)) $$;
create or replace function public.mcq_take(p_exam uuid,p_action text,p_question uuid default null,p_choice integer default null) returns jsonb language plpgsql security definer set search_path='' as $$ declare e public.mcq_exams; sid uuid; done boolean; begin
select * into e from public.mcq_exams where id=p_exam;
if not found or not e.approved or public.attendance_role() is distinct from 'student' or not coalesce(public.classroom_read(e.batch_id),false) then raise exception 'Not allowed'; end if;
select admission_id into sid from public.attendance_accounts where profile_id=auth.uid();
if sid is null or not public.classroom_child(sid) or now()<e.starts or now()>=e.ends then raise exception 'Exam closed'; end if;
if p_action='start' then insert into public.mcq_attempts(exam_id,student_id) values(e.id,sid) on conflict do nothing; end if;
select submitted into done from public.mcq_attempts where exam_id=e.id and student_id=sid for update;
if not found or done then raise exception 'Attempt closed'; end if;
if p_action='answer' then insert into public.mcq_answers values(e.id,sid,p_question,p_choice) on conflict(exam_id,student_id,question_id) do update set choice=excluded.choice;
elsif p_action='submit' then update public.mcq_attempts set submitted=true where exam_id=e.id and student_id=sid; return '{}'::jsonb;
elsif p_action<>'start' then raise exception 'Invalid action'; end if;
return jsonb_build_object('seconds',greatest(0,extract(epoch from e.ends-clock_timestamp())::integer),'questions',coalesce((select jsonb_agg(jsonb_build_object('id',q.id,'question',q.question,'options',q.options,'choice',a.choice) order by q.id) from public.mcq_questions x join public.mcq_bank q on q.id=x.question_id left join public.mcq_answers a on a.exam_id=e.id and a.student_id=sid and a.question_id=q.id where x.exam_id=e.id),'[]'::jsonb)); end $$;
revoke all on function public.mcq_create(uuid,uuid,text,timestamptz,timestamptz),public.mcq_manage(uuid,text,text,text[],integer,uuid),public.mcq_list(),public.mcq_take(uuid,text,uuid,integer) from public,anon;
grant execute on function public.mcq_create(uuid,uuid,text,timestamptz,timestamptz),public.mcq_manage(uuid,text,text,text[],integer,uuid),public.mcq_list(),public.mcq_take(uuid,text,uuid,integer) to authenticated;
commit;
