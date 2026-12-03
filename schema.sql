-- Run in Supabase SQL editor. Safe to rerun on v1.0.1.
create table if not exists public.profiles (id uuid primary key references auth.users(id) on delete cascade, role text not null check(role in ('student','teacher','guardian','admin')));
alter table public.profiles add column if not exists active boolean not null default true;
alter table public.profiles add column if not exists display_name text not null default '';
alter table public.profiles enable row level security;
revoke all on public.profiles from anon, authenticated;
grant select on public.profiles to authenticated;
drop policy if exists "Read own profile" on public.profiles;
create policy "Read own profile" on public.profiles for select to authenticated using (auth.uid() = id and active);
create table if not exists public.guardian_students (guardian_id uuid references public.profiles(id) on delete cascade, student_id uuid references public.profiles(id) on delete cascade, primary key(guardian_id,student_id), check(guardian_id <> student_id));
alter table public.guardian_students enable row level security;
revoke all on public.guardian_students from anon,authenticated;
grant select on public.guardian_students to authenticated;
drop policy if exists "Read own links" on public.guardian_students;
create policy "Read own links" on public.guardian_students for select to authenticated using (guardian_id=auth.uid() and exists(select 1 from public.profiles where id=auth.uid() and role='guardian' and active));
-- Create accounts in Authentication > Users; assign roles through SQL editor only.
-- insert into public.profiles(id,role,display_name) values ('USER_UUID','admin','Administrator');
-- update public.profiles set active=false where id='USER_UUID';
-- insert into public.guardian_students values ('GUARDIAN_UUID','STUDENT_UUID');

-- v1.0.3: admission records, accessible only to active administrators.
create table if not exists public.admissions (
 id uuid primary key default gen_random_uuid(),
 student_code text unique not null default ('IA-' || upper(replace(gen_random_uuid()::text,'-',''))),
 name text not null check(length(trim(name)) > 0), guardian text not null default '', phone text not null default '',
 class_name text not null default '', batch text not null default '', admission_date date not null default current_date,
 monthly_fee numeric(12,2) not null default 0 check(monthly_fee >= 0), active boolean not null default true
);
alter table public.admissions enable row level security;
revoke all on public.admissions from anon, authenticated;
grant select, insert, update on public.admissions to authenticated;
drop policy if exists admin_admissions on public.admissions;
create policy admin_admissions on public.admissions for all to authenticated using (exists(select 1 from public.profiles where id=auth.uid() and role='admin' and active)) with check (exists(select 1 from public.profiles where id=auth.uid() and role='admin' and active));
create or replace function public.update_admission(p_id uuid, p_data jsonb) returns void language sql security invoker set search_path = '' as $$
 update public.admissions set name=p_data->>'name', guardian=p_data->>'guardian', phone=p_data->>'phone', class_name=p_data->>'class_name', batch=p_data->>'batch', admission_date=(p_data->>'admission_date')::date, monthly_fee=(p_data->>'monthly_fee')::numeric, active=(p_data->>'active')::boolean where id=p_id;
$$;
revoke all on function public.update_admission(uuid,jsonb) from public, anon;
grant execute on function public.update_admission(uuid,jsonb) to authenticated;

-- v1.0.4: administrative directories (not authentication accounts).
create table if not exists public.teachers (
 id uuid primary key default gen_random_uuid(), code text unique not null default ('T-'||gen_random_uuid()::text),
 name text not null check(length(trim(name))>0), phone text not null default '', subject text not null default '', batch text not null default '', active boolean not null default true);
create table if not exists public.guardians (
 id uuid primary key default gen_random_uuid(), code text unique not null default ('G-'||gen_random_uuid()::text),
 name text not null check(length(trim(name))>0), phone text not null default '', relationship text not null default '', active boolean not null default true);
create table if not exists public.guardian_admissions (
 guardian_id uuid references public.guardians(id) on delete cascade, admission_id uuid references public.admissions(id) on delete cascade, primary key(guardian_id,admission_id));
do $$ declare t text; begin foreach t in array array['teachers','guardians','guardian_admissions'] loop
 execute format('alter table public.%I enable row level security',t);
 execute format('revoke all on public.%I from anon, authenticated',t);
 execute format('grant select, insert, update on public.%I to authenticated',t);
 execute format('drop policy if exists admin_directory on public.%I',t);
 execute format('create policy admin_directory on public.%I for all to authenticated using (exists(select 1 from public.profiles where id=auth.uid() and role=''admin'' and active)) with check (exists(select 1 from public.profiles where id=auth.uid() and role=''admin'' and active))',t);
 end loop; end $$;
create or replace function public.save_directory(p_kind text,p_id uuid,p_data jsonb) returns void language plpgsql security invoker set search_path='' as $$
begin
 if p_kind='teachers' then
 if p_id is null then insert into public.teachers(name,phone,subject,batch,active) values(p_data->>'name',p_data->>'phone',p_data->>'subject',p_data->>'batch',(p_data->>'active')::boolean);
 else update public.teachers set name=p_data->>'name',phone=p_data->>'phone',subject=p_data->>'subject',batch=p_data->>'batch',active=(p_data->>'active')::boolean where id=p_id; end if;
 elsif p_kind='guardians' then
 if p_id is null then insert into public.guardians(name,phone,relationship,active) values(p_data->>'name',p_data->>'phone',p_data->>'relationship',(p_data->>'active')::boolean);
 else update public.guardians set name=p_data->>'name',phone=p_data->>'phone',relationship=p_data->>'relationship',active=(p_data->>'active')::boolean where id=p_id; end if;
 else raise exception 'Invalid directory'; end if;
end $$;
revoke all on function public.save_directory(text,uuid,jsonb) from public,anon;
grant execute on function public.save_directory(text,uuid,jsonb) to authenticated;
grant delete on public.guardian_admissions to authenticated;
create or replace function public.set_guardian_link(p_guardian uuid,p_student uuid,p_link boolean) returns void language plpgsql security invoker set search_path='' as $$ begin
 if p_link then insert into public.guardian_admissions values(p_guardian,p_student) on conflict do nothing;
 else delete from public.guardian_admissions where guardian_id=p_guardian and admission_id=p_student; end if;
end $$;
revoke all on function public.set_guardian_link(uuid,uuid,boolean) from public,anon;
grant execute on function public.set_guardian_link(uuid,uuid,boolean) to authenticated;

-- v1.0.5 additive academic master records
create table if not exists public.academic_classes(id uuid primary key default gen_random_uuid(),name text not null unique check(trim(name)<>''),active boolean not null default true);
create table if not exists public.academic_subjects(id uuid primary key default gen_random_uuid(),name text not null unique check(trim(name)<>''),active boolean not null default true);
create table if not exists public.academic_batches(id uuid primary key default gen_random_uuid(),code text not null unique default ('B-'||gen_random_uuid()::text),name text not null check(trim(name)<>''),class_id uuid not null references public.academic_classes(id),session text not null check(trim(session)<>''),timing text not null default '',capacity integer not null check(capacity>0),monthly_fee numeric(12,2) not null check(monthly_fee>=0),active boolean not null default true,unique(class_id,name,session));
do $$ declare t text; begin foreach t in array array['academic_classes','academic_subjects','academic_batches'] loop
 execute format('alter table public.%I enable row level security',t);
 execute format('revoke all on public.%I from anon,authenticated',t);
 execute format('grant select,insert,update on public.%I to authenticated',t);
 execute format('drop policy if exists admin_academic on public.%I',t);
 execute format('create policy admin_academic on public.%I for all to authenticated using (exists(select 1 from public.profiles where id=auth.uid() and role=''admin'' and active)) with check (exists(select 1 from public.profiles where id=auth.uid() and role=''admin'' and active))',t);
 end loop; end $$;
create or replace function public.save_academic(p_kind text,p_id uuid,p_data jsonb) returns void language plpgsql security invoker set search_path='' as $$
begin
 if not exists(select 1 from public.profiles where id=auth.uid() and role='admin' and active) then raise exception 'Admin required'; end if;
 if p_kind in ('academic_classes','academic_subjects') then
 if p_id is null then execute format('insert into public.%I(name,active) values($1,$2)',p_kind) using p_data->>'name',(p_data->>'active')::boolean;
 else execute format('update public.%I set name=$1,active=$2 where id=$3',p_kind) using p_data->>'name',(p_data->>'active')::boolean,p_id; end if;
 elsif p_kind='academic_batches' then
 if p_id is null then insert into public.academic_batches(name,class_id,session,timing,capacity,monthly_fee,active) values(p_data->>'name',(p_data->>'class_id')::uuid,p_data->>'session',p_data->>'timing',(p_data->>'capacity')::integer,(p_data->>'monthly_fee')::numeric,(p_data->>'active')::boolean);
 else update public.academic_batches set name=p_data->>'name',class_id=(p_data->>'class_id')::uuid,session=p_data->>'session',timing=p_data->>'timing',capacity=(p_data->>'capacity')::integer,monthly_fee=(p_data->>'monthly_fee')::numeric,active=(p_data->>'active')::boolean where id=p_id; end if;
 else raise exception 'Invalid academic table'; end if;
end $$;
revoke all on function public.save_academic(text,uuid,jsonb) from public,anon;
grant execute on function public.save_academic(text,uuid,jsonb) to authenticated;

-- v1.0.6: attendance; explicit account links, no inference from names.
create table if not exists public.attendance_accounts(profile_id uuid primary key references public.profiles(id), admission_id uuid unique references public.admissions(id), teacher_id uuid unique references public.teachers(id), guardian_id uuid unique references public.guardians(id), check(num_nonnulls(admission_id,teacher_id,guardian_id)=1));
create table if not exists public.batch_students(batch_id uuid references public.academic_batches(id), admission_id uuid references public.admissions(id), primary key(batch_id,admission_id));
create table if not exists public.batch_teachers(batch_id uuid references public.academic_batches(id), teacher_id uuid references public.teachers(id), primary key(batch_id,teacher_id));
create table if not exists public.teacher_subjects(teacher_id uuid references public.teachers(id), subject_id uuid references public.academic_subjects(id), primary key(teacher_id,subject_id));
create table if not exists public.attendance(batch_id uuid, admission_id uuid, day date not null, status text not null check(status in ('Present','Absent','Late','Leave')), updated_by uuid not null references public.profiles(id), updated_at timestamptz not null default now(), primary key(batch_id,admission_id,day), foreign key(batch_id,admission_id) references public.batch_students(batch_id,admission_id));
do $$ declare t text; begin foreach t in array array['attendance_accounts','batch_students','batch_teachers','teacher_subjects','attendance'] loop
 execute format('alter table public.%I enable row level security',t);
 execute format('revoke all on public.%I from anon,authenticated',t);
 end loop; end $$;
create or replace function public.attendance_role() returns text language sql stable security definer set search_path='' as $$ select role from public.profiles where id=auth.uid() and active $$;
create or replace function public.can_mark(p_batch uuid) returns boolean language sql stable security definer set search_path='' as $$ select coalesce(public.attendance_role()='admin' or (public.attendance_role()='teacher' and exists(select 1 from public.attendance_accounts a join public.teachers t on t.id=a.teacher_id join public.batch_teachers b on b.teacher_id=t.id where a.profile_id=auth.uid() and t.active and b.batch_id=p_batch)),false) $$;
create or replace function public.attendance_batches() returns table(id uuid,name text) language sql stable security definer set search_path='' as $$ select b.id,b.name from public.academic_batches b where b.active and public.can_mark(b.id) order by b.name $$;
create or replace function public.attendance_roster(p_batch uuid,p_day date) returns table(id uuid,name text,status text) language sql stable security definer set search_path='' as $$ select s.id,s.name,coalesce(a.status,'') from public.batch_students bs join public.admissions s on s.id=bs.admission_id left join public.attendance a on a.batch_id=bs.batch_id and a.admission_id=s.id and a.day=p_day where bs.batch_id=p_batch and s.active and public.can_mark(p_batch) order by s.name $$;
create or replace function public.save_attendance(p_batch uuid,p_day date,p_rows jsonb) returns void language plpgsql security definer set search_path='' as $$ begin
 if not public.can_mark(p_batch) or not exists(select 1 from public.academic_batches where id=p_batch and active) or p_day is null or p_day>current_date then raise exception 'Not permitted'; end if;
 if exists(select 1 from jsonb_to_recordset(p_rows) x(id uuid,status text) where not exists(select 1 from public.batch_students bs join public.admissions s on s.id=bs.admission_id where bs.batch_id=p_batch and bs.admission_id=x.id and s.active)) then raise exception 'Invalid roster'; end if;
 insert into public.attendance(batch_id,admission_id,day,status,updated_by) select p_batch,x.id,p_day,x.status,auth.uid() from jsonb_to_recordset(p_rows) x(id uuid,status text) on conflict(batch_id,admission_id,day) do update set status=excluded.status,updated_by=excluded.updated_by,updated_at=now(); end $$;
create or replace function public.attendance_history() returns table(name text,batch text,day date,status text) language sql stable security definer set search_path='' as $$ select s.name,b.name,r.day,r.status from public.attendance r join public.admissions s on s.id=r.admission_id join public.academic_batches b on b.id=r.batch_id where public.can_mark(r.batch_id) or exists(select 1 from public.attendance_accounts a where a.profile_id=auth.uid() and ((public.attendance_role()='student' and a.admission_id=s.id) or (public.attendance_role()='guardian' and exists(select 1 from public.guardian_admissions g join public.guardians gg on gg.id=g.guardian_id where g.guardian_id=a.guardian_id and g.admission_id=s.id and gg.active)))) order by r.day desc limit 1000 $$;
revoke all on function public.attendance_role(),public.can_mark(uuid),public.attendance_batches(),public.attendance_roster(uuid,date),public.save_attendance(uuid,date,jsonb),public.attendance_history() from public,anon;
grant execute on function public.attendance_batches(),public.attendance_roster(uuid,date),public.save_attendance(uuid,date,jsonb),public.attendance_history() to authenticated;

-- v1.0.7 weekly routine
create table if not exists public.class_routine(id uuid primary key default gen_random_uuid(),batch_id uuid not null references public.academic_batches(id),teacher_id uuid not null references public.teachers(id),subject_id uuid not null references public.academic_subjects(id),weekday integer not null check(weekday between 1 and 7),starts time not null,ends time not null,cancelled boolean not null default false,check(starts<ends));
alter table public.class_routine enable row level security;
revoke all on public.class_routine from anon,authenticated;
create or replace function public.routine_options() returns jsonb language plpgsql security definer set search_path='' as $$ begin
 if public.attendance_role() is distinct from 'admin' then raise exception 'Admin required'; end if;
 return jsonb_build_object('batches',coalesce((select jsonb_agg(jsonb_build_object('id',id,'name',name)) from public.academic_batches where active),'[]'::jsonb),'teachers',coalesce((select jsonb_agg(jsonb_build_object('id',id,'name',name)) from public.teachers where active),'[]'::jsonb),'subjects',coalesce((select jsonb_agg(jsonb_build_object('id',id,'name',name)) from public.academic_subjects where active),'[]'::jsonb)); end $$;
create or replace function public.routine_list() returns table(id uuid,batch_id uuid,teacher_id uuid,subject_id uuid,batch text,teacher text,subject text,weekday integer,starts time,ends time,cancelled boolean) language sql stable security definer set search_path='' as $$
 select r.id,r.batch_id,r.teacher_id,r.subject_id,b.name,t.name,s.name,r.weekday,r.starts,r.ends,r.cancelled from public.class_routine r join public.academic_batches b on b.id=r.batch_id join public.teachers t on t.id=r.teacher_id join public.academic_subjects s on s.id=r.subject_id where public.attendance_role()='admin' or (b.active and t.active and s.active and exists(select 1 from public.attendance_accounts a where a.profile_id=auth.uid() and ((public.attendance_role()='teacher' and a.teacher_id=r.teacher_id) or (public.attendance_role()='student' and exists(select 1 from public.batch_students bs join public.admissions st on st.id=bs.admission_id where bs.batch_id=r.batch_id and bs.admission_id=a.admission_id and st.active)) or (public.attendance_role()='guardian' and exists(select 1 from public.guardian_admissions g join public.guardians gg on gg.id=g.guardian_id join public.batch_students bs on bs.admission_id=g.admission_id join public.admissions st on st.id=bs.admission_id where g.guardian_id=a.guardian_id and gg.active and st.active and bs.batch_id=r.batch_id))))) order by r.weekday,r.starts $$;
create or replace function public.save_routine(p_id uuid,p_batch uuid,p_teacher uuid,p_subject uuid,p_day integer,p_start time,p_end time,p_cancel boolean) returns void language plpgsql security definer set search_path='' as $$ begin
 if public.attendance_role() is distinct from 'admin' then raise exception 'Admin required'; end if;
 lock table public.class_routine in share row exclusive mode;
 if not exists(select 1 from public.academic_batches where id=p_batch and active) or not exists(select 1 from public.teachers where id=p_teacher and active) or not exists(select 1 from public.academic_subjects where id=p_subject and active) then raise exception 'Inactive selection'; end if;
 if not p_cancel and exists(select 1 from public.class_routine r where r.id is distinct from p_id and not r.cancelled and r.weekday=p_day and (r.teacher_id=p_teacher or r.batch_id=p_batch) and r.starts<p_end and r.ends>p_start) then raise exception 'Schedule conflict'; end if;
 if p_id is null then insert into public.class_routine(batch_id,teacher_id,subject_id,weekday,starts,ends,cancelled) values(p_batch,p_teacher,p_subject,p_day,p_start,p_end,p_cancel); else update public.class_routine set batch_id=p_batch,teacher_id=p_teacher,subject_id=p_subject,weekday=p_day,starts=p_start,ends=p_end,cancelled=p_cancel where id=p_id; if not found then raise exception 'Unknown routine'; end if; end if; end $$;
revoke all on function public.routine_options(),public.routine_list(),public.save_routine(uuid,uuid,uuid,uuid,integer,time,time,boolean) from public,anon;
grant execute on function public.routine_options(),public.routine_list(),public.save_routine(uuid,uuid,uuid,uuid,integer,time,time,boolean) to authenticated;

-- v1.0.8: immutable fee charges and payment ledger
create table if not exists public.fee_charges(id uuid primary key default gen_random_uuid(), admission_id uuid not null references public.admissions(id), period date not null check(extract(day from period)=1), kind text not null check(kind in ('Monthly','Admission')), amount numeric(12,2) not null check(amount>0), discount numeric(12,2) not null default 0 check(discount>=0 and discount<=amount), unique(admission_id,period,kind));
create table if not exists public.fee_payments(id uuid primary key, charge_id uuid not null references public.fee_charges(id), amount numeric(12,2) not null check(amount>0), method text not null check(method in ('Cash','UPI','Bank')), received_at timestamptz not null default now(), received_by uuid not null references public.profiles(id));
alter table public.fee_charges enable row level security;
alter table public.fee_payments enable row level security;
revoke all on public.fee_charges,public.fee_payments from anon,authenticated;
create or replace function public.fee_students() returns table(id uuid,name text,monthly_fee numeric) language sql stable security definer set search_path='' as $$ select a.id,a.name,a.monthly_fee from public.admissions a where a.active and public.attendance_role()='admin' order by a.name $$;
create or replace function public.fee_create(p_student uuid,p_period date,p_kind text,p_amount numeric,p_discount numeric) returns void language plpgsql security definer set search_path='' as $$ begin
 if public.attendance_role() is distinct from 'admin' then raise exception 'Admin required'; end if;
 if not exists(select 1 from public.admissions where id=p_student and active) then raise exception 'Invalid student'; end if;
 insert into public.fee_charges(admission_id,period,kind,amount,discount) values(p_student,p_period,p_kind,p_amount,p_discount); end $$;
create or replace function public.fee_pay(p_id uuid,p_charge uuid,p_amount numeric,p_method text) returns void language plpgsql security definer set search_path='' as $$ declare due numeric; begin
 if public.attendance_role() is distinct from 'admin' then raise exception 'Admin required'; end if;
 perform 1 from public.fee_charges where id=p_charge for update;
 if not found then raise exception 'Unknown charge'; end if;
 if exists(select 1 from public.fee_payments where id=p_id and charge_id=p_charge and amount=p_amount and method=p_method) then return; end if;
 select c.amount-c.discount-coalesce((select sum(p.amount) from public.fee_payments p where p.charge_id=c.id),0) into due from public.fee_charges c where c.id=p_charge;
 if p_amount is null or p_amount<=0 or p_amount>due or p_amount<>round(p_amount,2) then raise exception 'Invalid payment'; end if;
 insert into public.fee_payments(id,charge_id,amount,method,received_by) values(p_id,p_charge,p_amount,p_method,auth.uid()); end $$;
create or replace function public.fee_list() returns table(id uuid,name text,period date,kind text,amount numeric,discount numeric,paid numeric,due numeric,payments jsonb) language sql stable security definer set search_path='' as $$
 select c.id,s.name,c.period,c.kind,c.amount,c.discount,coalesce(p.total,0),c.amount-c.discount-coalesce(p.total,0),coalesce(p.history,'[]'::jsonb) from public.fee_charges c join public.admissions s on s.id=c.admission_id left join lateral (select sum(f.amount) total,jsonb_agg(jsonb_build_object('receipt','IA-'||upper(f.id::text),'amount',f.amount,'method',f.method,'date',f.received_at) order by f.received_at desc) history from public.fee_payments f where f.charge_id=c.id) p on true where public.attendance_role()='admin' or exists(select 1 from public.attendance_accounts a where a.profile_id=auth.uid() and ((public.attendance_role()='student' and a.admission_id=s.id) or (public.attendance_role()='guardian' and exists(select 1 from public.guardian_admissions g join public.guardians gg on gg.id=g.guardian_id where g.guardian_id=a.guardian_id and g.admission_id=s.id and gg.active)))) order by c.period desc,s.name $$;
revoke all on function public.fee_students(),public.fee_create(uuid,date,text,numeric,numeric),public.fee_pay(uuid,uuid,numeric,text),public.fee_list() from public,anon;
grant execute on function public.fee_students(),public.fee_create(uuid,date,text,numeric,numeric),public.fee_pay(uuid,uuid,numeric,text),public.fee_list() to authenticated;

-- v1.0.9 Digital classroom (text assignments and notes)
create table if not exists public.classroom_posts(id uuid primary key default gen_random_uuid(),batch_id uuid not null references public.academic_batches(id),subject_id uuid not null references public.academic_subjects(id),kind text not null check(kind in ('Homework','Study materials')),title text not null check(length(title) between 1 and 200),body text not null check(length(body) between 1 and 20000),deadline date,author uuid not null references public.profiles(id),created_at timestamptz not null default now(),check(kind <> 'Homework' or deadline is not null));
create table if not exists public.classroom_submissions(post_id uuid references public.classroom_posts(id),student_id uuid references public.admissions(id),answer text not null check(length(answer) between 1 and 20000),submitted_at timestamptz not null default now(),feedback text,primary key(post_id,student_id));
alter table public.classroom_posts enable row level security;
alter table public.classroom_submissions enable row level security;
revoke all on public.classroom_posts,public.classroom_submissions from anon,authenticated;
create or replace function public.classroom_child(p_student uuid) returns boolean language sql stable security definer set search_path='' as $$ select exists(select 1 from public.attendance_accounts a join public.admissions s on s.id=p_student and s.active where a.profile_id=auth.uid() and ((public.attendance_role()='student' and a.admission_id=s.id) or (public.attendance_role()='guardian' and exists(select 1 from public.guardian_admissions g join public.guardians gg on gg.id=g.guardian_id and gg.active where g.guardian_id=a.guardian_id and g.admission_id=s.id)))) $$;
create or replace function public.classroom_read(p_batch uuid) returns boolean language sql stable security definer set search_path='' as $$ select exists(select 1 from public.academic_batches b where b.id=p_batch and b.active and (public.can_mark(b.id) or exists(select 1 from public.batch_students bs where bs.batch_id=b.id and public.classroom_child(bs.admission_id)))) $$;
create or replace function public.classroom_options() returns jsonb language sql stable security definer set search_path='' as $$ select jsonb_build_object('batches',coalesce((select jsonb_agg(to_jsonb(b)) from public.attendance_batches() b),'[]'::jsonb),'subjects',coalesce((select jsonb_agg(jsonb_build_object('id',id,'name',name)) from public.academic_subjects where active and public.attendance_role() in ('admin','teacher')),'[]'::jsonb)) $$;
create or replace function public.classroom_create(p_batch uuid,p_subject uuid,p_kind text,p_title text,p_body text,p_deadline date) returns void language plpgsql security definer set search_path='' as $$ begin if not public.can_mark(p_batch) or not public.classroom_read(p_batch) or not exists(select 1 from public.academic_subjects where id=p_subject and active) then raise exception 'Not allowed'; end if; insert into public.classroom_posts(batch_id,subject_id,kind,title,body,deadline,author) values(p_batch,p_subject,p_kind,p_title,p_body,p_deadline,auth.uid()); end $$;
create or replace function public.classroom_list(p_kind text) returns table(id uuid,title text,body text,batch text,subject text,deadline date,submissions jsonb) language sql stable security definer set search_path='' as $$ select p.id,p.title,p.body,b.name,s.name,p.deadline,coalesce((select jsonb_agg(jsonb_build_object('student_id',a.id,'name',a.name,'answer',r.answer,'feedback',r.feedback)) from public.batch_students bs join public.admissions a on a.id=bs.admission_id and a.active left join public.classroom_submissions r on r.post_id=p.id and r.student_id=a.id where bs.batch_id=p.batch_id and (public.can_mark(p.batch_id) or public.classroom_child(a.id))),'[]'::jsonb) from public.classroom_posts p join public.academic_batches b on b.id=p.batch_id join public.academic_subjects s on s.id=p.subject_id where p.kind=p_kind and public.classroom_read(p.batch_id) order by p.created_at desc limit 200 $$;
create or replace function public.classroom_submit(p_post uuid,p_answer text) returns void language plpgsql security definer set search_path='' as $$ declare sid uuid; begin if public.attendance_role() is distinct from 'student' then raise exception 'Student required'; end if; select a.admission_id into sid from public.attendance_accounts a where a.profile_id=auth.uid(); if sid is null or not public.classroom_child(sid) or not exists(select 1 from public.classroom_posts p join public.batch_students bs on bs.batch_id=p.batch_id and bs.admission_id=sid where p.id=p_post and p.kind='Homework' and p.deadline >= (now() at time zone 'Asia/Kolkata')::date and public.classroom_read(p.batch_id)) then raise exception 'Not allowed or deadline passed'; end if; insert into public.classroom_submissions(post_id,student_id,answer) values(p_post,sid,p_answer) on conflict(post_id,student_id) do update set answer=excluded.answer,submitted_at=now(),feedback=null; end $$;
create or replace function public.classroom_review(p_post uuid,p_student uuid,p_feedback text) returns void language plpgsql security definer set search_path='' as $$ begin if not exists(select 1 from public.classroom_posts p where p.id=p_post and public.can_mark(p.batch_id) and public.classroom_read(p.batch_id)) then raise exception 'Not allowed'; end if; update public.classroom_submissions set feedback=left(p_feedback,4000) where post_id=p_post and student_id=p_student; if not found then raise exception 'No submission'; end if; end $$;
revoke all on function public.classroom_child(uuid),public.classroom_read(uuid),public.classroom_options(),public.classroom_create(uuid,uuid,text,text,text,date),public.classroom_list(text),public.classroom_submit(uuid,text),public.classroom_review(uuid,uuid,text) from public,anon;
grant execute on function public.classroom_options(),public.classroom_create(uuid,uuid,text,text,text,date),public.classroom_list(text),public.classroom_submit(uuid,text),public.classroom_review(uuid,uuid,text) to authenticated;

-- v1.1.3: administrator-only account and allocation tools
create or replace function public.manage_academy(p_action text,p_a uuid,p_b uuid,p_role text,p_active boolean) returns void language plpgsql security definer set search_path='' as $$
begin
 if public.attendance_role() is distinct from 'admin' then raise exception 'Admin required'; end if;
 if p_action='profile' then
  if p_role not in ('student','teacher','guardian') or p_role is null or exists(select 1 from public.profiles where id=p_a and (role='admin' or role<>p_role)) then raise exception 'Invalid role'; end if;
  insert into public.profiles(id,role,active) values(p_a,p_role,p_active) on conflict(id) do update set active=excluded.active;
 elsif p_action='link' then
  if not exists(select 1 from public.profiles where id=p_a and role=p_role and role in ('student','teacher','guardian')) then raise exception 'Role mismatch'; end if;
  insert into public.attendance_accounts(profile_id,admission_id,teacher_id,guardian_id) values(p_a,case when p_role='student' then p_b end,case when p_role='teacher' then p_b end,case when p_role='guardian' then p_b end) on conflict(profile_id) do update set admission_id=excluded.admission_id,teacher_id=excluded.teacher_id,guardian_id=excluded.guardian_id;
 elsif p_action='student_batch' then insert into public.batch_students(batch_id,admission_id) values(p_b,p_a) on conflict do nothing;
 elsif p_action='teacher_batch' then insert into public.batch_teachers(batch_id,teacher_id) values(p_b,p_a) on conflict do nothing;
 elsif p_action='teacher_subject' then insert into public.teacher_subjects(teacher_id,subject_id) values(p_a,p_b) on conflict do nothing;
 elsif p_action='guardian_child' then insert into public.guardian_admissions(guardian_id,admission_id) values(p_a,p_b) on conflict do nothing;
 else raise exception 'Unknown action'; end if;
end $$;
revoke all on function public.manage_academy(text,uuid,uuid,text,boolean) from public,anon;
grant execute on function public.manage_academy(text,uuid,uuid,text,boolean) to authenticated;

-- v1.1.4 exams and marks; published results are immutable.
create table if not exists public.academy_exams(id uuid primary key default gen_random_uuid(),batch_id uuid not null references public.academic_batches(id),subject_id uuid not null references public.academic_subjects(id),title text not null check(length(title) between 1 and 200),exam_day date not null,full_marks integer not null check(full_marks between 1 and 10000),pass_marks integer not null check(pass_marks between 0 and full_marks),published boolean not null default false);
create table if not exists public.academy_marks(exam_id uuid references public.academy_exams(id),student_id uuid references public.admissions(id),marks integer not null check(marks>=0),primary key(exam_id,student_id));
alter table public.academy_exams enable row level security;
alter table public.academy_marks enable row level security;
revoke all on public.academy_exams,public.academy_marks from anon,authenticated;
create or replace function public.exam_staff(b uuid,s uuid) returns boolean language sql stable security definer set search_path='' as $$ select public.can_mark(b) and (public.attendance_role()='admin' or exists(select 1 from public.attendance_accounts a join public.teacher_subjects t on t.teacher_id=a.teacher_id where a.profile_id=auth.uid() and t.subject_id=s)) $$;
create or replace function public.exam_create(p_batch uuid,p_subject uuid,p_title text,p_day date,p_full integer,p_pass integer) returns void language plpgsql security definer set search_path='' as $$ begin
if public.attendance_role() is distinct from 'admin' then raise exception 'Admin required'; end if;
insert into public.academy_exams(batch_id,subject_id,title,exam_day,full_marks,pass_marks) values(p_batch,p_subject,p_title,p_day,p_full,p_pass); end $$;
create or replace function public.exam_mark(p_exam uuid,p_student uuid,p_marks integer) returns void language plpgsql security definer set search_path='' as $$ declare e public.academy_exams; begin
select * into e from public.academy_exams where id=p_exam for update;
if not found or e.published or not public.exam_staff(e.batch_id,e.subject_id) or p_marks is null or p_marks not between 0 and e.full_marks or not exists(select 1 from public.batch_students b join public.admissions a on a.id=b.admission_id and a.active where b.batch_id=e.batch_id and b.admission_id=p_student) then raise exception 'Invalid mark or permission'; end if;
insert into public.academy_marks values(p_exam,p_student,p_marks) on conflict(exam_id,student_id) do update set marks=excluded.marks; end $$;
create or replace function public.exam_publish(p_exam uuid) returns void language plpgsql security definer set search_path='' as $$ declare e public.academy_exams; begin
if public.attendance_role() is distinct from 'admin' then raise exception 'Admin required'; end if;
select * into e from public.academy_exams where id=p_exam for update;
if not found or not exists(select 1 from public.batch_students b join public.admissions a on a.id=b.admission_id and a.active where b.batch_id=e.batch_id) or exists(select 1 from public.batch_students b join public.admissions a on a.id=b.admission_id and a.active where b.batch_id=e.batch_id and not exists(select 1 from public.academy_marks m where m.exam_id=e.id and m.student_id=a.id)) then raise exception 'Incomplete roster'; end if;
update public.academy_exams set published=true where id=p_exam; end $$;
create or replace function public.exam_list() returns table(id uuid,title text,batch text,subject text,exam_day date,full_marks integer,pass_marks integer,published boolean,roster jsonb) language sql stable security definer set search_path='' as $$
select e.id,e.title,b.name,s.name,e.exam_day,e.full_marks,e.pass_marks,e.published,coalesce((select jsonb_agg(jsonb_build_object('id',a.id,'name',a.name,'marks',m.marks) order by a.name) from public.batch_students bs join public.admissions a on a.id=bs.admission_id and a.active left join public.academy_marks m on m.exam_id=e.id and m.student_id=a.id where bs.batch_id=e.batch_id and (public.exam_staff(e.batch_id,e.subject_id) or (e.published and public.classroom_child(a.id)))),'[]'::jsonb) from public.academy_exams e join public.academic_batches b on b.id=e.batch_id join public.academic_subjects s on s.id=e.subject_id where public.exam_staff(e.batch_id,e.subject_id) or (e.published and exists(select 1 from public.batch_students bs where bs.batch_id=e.batch_id and public.classroom_child(bs.admission_id))) order by e.exam_day desc $$;
revoke all on function public.exam_staff(uuid,uuid),public.exam_create(uuid,uuid,text,date,integer,integer),public.exam_mark(uuid,uuid,integer),public.exam_publish(uuid),public.exam_list() from public,anon;
grant execute on function public.exam_create(uuid,uuid,text,date,integer,integer),public.exam_mark(uuid,uuid,integer),public.exam_publish(uuid),public.exam_list() to authenticated;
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
begin;
create table if not exists public.academy_notices(id uuid primary key default gen_random_uuid(),batch_id uuid references public.academic_batches(id),title text not null check(length(trim(title)) between 1 and 200),body text not null check(length(trim(body)) between 1 and 10000),urgent boolean not null default false,author uuid not null references public.profiles(id),created_at timestamptz not null default now(),archived boolean not null default false);
create table if not exists public.notice_reads(notice_id uuid references public.academy_notices(id) on delete cascade,profile_id uuid references public.profiles(id) on delete cascade,read_at timestamptz not null default now(),primary key(notice_id,profile_id));
alter table public.academy_notices enable row level security;
alter table public.notice_reads enable row level security;
revoke all on public.academy_notices,public.notice_reads from public,anon,authenticated;
create or replace function public.notice_visible(n public.academy_notices) returns boolean language sql stable security definer set search_path='' as $$ select coalesce(public.attendance_role()='admin' or (public.attendance_role() is not null and (not n.archived or n.author=auth.uid()) and (n.batch_id is null or public.classroom_read(n.batch_id))),false) $$;
create or replace function public.notice_list() returns table(id uuid,title text,body text,batch text,urgent boolean,created_at timestamptz,archived boolean,is_read boolean,can_archive boolean) language sql stable security definer set search_path='' as $$ select n.id,n.title,n.body,coalesce(b.name,'All'),n.urgent,n.created_at,n.archived,r.profile_id is not null,public.attendance_role()='admin' or (n.author=auth.uid() and public.can_mark(n.batch_id)) from public.academy_notices n left join public.academic_batches b on b.id=n.batch_id left join public.notice_reads r on r.notice_id=n.id and r.profile_id=auth.uid() where public.notice_visible(n) order by n.archived,n.urgent desc,n.created_at desc limit 200 $$;
create or replace function public.notice_create(p_batch uuid,p_title text,p_body text,p_urgent boolean) returns void language plpgsql security definer set search_path='' as $$ begin if not coalesce(public.attendance_role()='admin' or (public.attendance_role()='teacher' and p_batch is not null and public.can_mark(p_batch)),false) then raise exception 'Not allowed'; end if; if p_batch is not null and not exists(select 1 from public.academic_batches where id=p_batch and active) then raise exception 'Invalid batch'; end if; insert into public.academy_notices(batch_id,title,body,urgent,author) values(p_batch,trim(p_title),trim(p_body),p_urgent,auth.uid()); end $$;
create or replace function public.notice_read(p_id uuid) returns void language plpgsql security definer set search_path='' as $$ begin if not exists(select 1 from public.academy_notices n where n.id=p_id and public.notice_visible(n)) then raise exception 'Not allowed'; end if; insert into public.notice_reads(notice_id,profile_id) values(p_id,auth.uid()) on conflict do nothing; end $$;
create or replace function public.notice_archive(p_id uuid) returns void language plpgsql security definer set search_path='' as $$ begin update public.academy_notices n set archived=true where n.id=p_id and (public.attendance_role()='admin' or (public.attendance_role()='teacher' and n.author=auth.uid() and public.can_mark(n.batch_id))); if not found then raise exception 'Not allowed'; end if; end $$;
revoke all on function public.notice_visible(public.academy_notices),public.notice_list(),public.notice_create(uuid,text,text,boolean),public.notice_read(uuid),public.notice_archive(uuid) from public,anon;
grant execute on function public.notice_list(),public.notice_create(uuid,text,text,boolean),public.notice_read(uuid),public.notice_archive(uuid) to authenticated;
commit;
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
begin;
create or replace function public.admin_month_report(p_month date) returns jsonb language plpgsql stable security definer set search_path='' as $$
declare result jsonb; next_month date;
begin
 if public.attendance_role() is distinct from 'admin' then raise exception 'Admin required'; end if;
 if p_month is null or extract(day from p_month)<>1 then raise exception 'Invalid month'; end if;
 next_month := (p_month + interval '1 month')::date;
 select jsonb_build_object('students',(select count(*) from public.admissions where active),'teachers',(select count(*) from public.teachers where active),'batches',(select count(*) from public.academic_batches where active),'present',(select count(*) from public.attendance where day>=p_month and day<next_month and status='Present'),'late',(select count(*) from public.attendance where day>=p_month and day<next_month and status='Late'),'absent',(select count(*) from public.attendance where day>=p_month and day<next_month and status='Absent'),'leave',(select count(*) from public.attendance where day>=p_month and day<next_month and status='Leave'),'charged',coalesce(sum(c.amount),0),'discount',coalesce(sum(c.discount),0),'paid',coalesce(sum(p.total),0),'due',coalesce(sum(c.amount-c.discount-coalesce(p.total,0)),0),'exams',(select count(*) from public.academy_exams where exam_day>=p_month and exam_day<next_month),'published',(select count(*) from public.academy_exams where exam_day>=p_month and exam_day<next_month and published)) into result from public.fee_charges c left join lateral (select sum(f.amount) total from public.fee_payments f where f.charge_id=c.id) p on true where c.period=p_month;
 return result;
end $$;
revoke all on function public.admin_month_report(date) from public,anon;
grant execute on function public.admin_month_report(date) to authenticated;
commit;
begin;
create or replace function public.my_academy_batches() returns table(name text,session text,timing text,subjects text) language sql stable security definer set search_path='' as $$
select b.name,b.session,b.timing,coalesce((select string_agg(s.name,', ' order by s.name) from public.teacher_subjects ts join public.academic_subjects s on s.id=ts.subject_id and s.active where ts.teacher_id=t.id),'') from public.attendance_accounts a join public.teachers t on t.id=a.teacher_id and t.active join public.batch_teachers bt on bt.teacher_id=t.id join public.academic_batches b on b.id=bt.batch_id and b.active where a.profile_id=auth.uid() and public.attendance_role()='teacher' order by b.name $$;
create or replace function public.my_academy_children() returns table(name text,class_name text,batch text) language sql stable security definer set search_path='' as $$
select s.name,s.class_name,coalesce((select string_agg(b.name,', ' order by b.name) from public.batch_students bs join public.academic_batches b on b.id=bs.batch_id and b.active where bs.admission_id=s.id),'') from public.attendance_accounts a join public.guardians g on g.id=a.guardian_id and g.active join public.guardian_admissions ga on ga.guardian_id=g.id join public.admissions s on s.id=ga.admission_id and s.active where a.profile_id=auth.uid() and public.attendance_role()='guardian' order by s.name $$;
revoke all on function public.my_academy_batches(),public.my_academy_children() from public,anon;
grant execute on function public.my_academy_batches(),public.my_academy_children() to authenticated;
commit;
-- v1.3.4 additive migration; run as project owner after existing schema/migrations.
begin;
create table if not exists public.academy_settings (
 id integer primary key check(id=1), name text not null check(length(trim(name)) between 1 and 150),
 address text not null default '' check(length(address)<=1000), phone text not null default '' check(length(phone)<=100),
 email text not null default '' check(length(email)<=254), updated_at timestamptz not null default now()
);
insert into public.academy_settings(id,name) values(1,'INNOVA ACADEMY') on conflict(id) do nothing;
alter table public.academy_settings enable row level security;
revoke all on public.academy_settings from public,anon,authenticated;
grant select,update on public.academy_settings to authenticated;
drop policy if exists academy_settings_read on public.academy_settings;
create policy academy_settings_read on public.academy_settings for select to authenticated using(public.attendance_role() is not null);
drop policy if exists academy_settings_write on public.academy_settings;
create policy academy_settings_write on public.academy_settings for update to authenticated using(public.attendance_role()='admin') with check(public.attendance_role()='admin');
create or replace function public.save_academy_settings(p_name text,p_address text,p_phone text,p_email text) returns void language plpgsql security invoker set search_path='' as $$
begin
 if public.attendance_role() is distinct from 'admin' then raise exception 'Admin required'; end if;
 update public.academy_settings set name=trim(p_name),address=trim(p_address),phone=trim(p_phone),email=trim(p_email),updated_at=now() where id=1;
end $$;
revoke all on function public.save_academy_settings(text,text,text,text) from public,anon;
grant execute on function public.save_academy_settings(text,text,text,text) to authenticated;
-- Only active, unlinked directory records; no Auth users or passwords exposed.
create or replace function public.provision_candidates(p_role text) returns table(id uuid,name text,code text) language plpgsql stable security definer set search_path='' as $$
begin
 if public.attendance_role() is distinct from 'admin' then raise exception 'Admin required'; end if;
 return query
 select a.id,a.name,a.student_code from public.admissions a where p_role='student' and a.active and not exists(select 1 from public.attendance_accounts l where l.admission_id=a.id)
 union all select t.id,t.name,t.code from public.teachers t where p_role='teacher' and t.active and not exists(select 1 from public.attendance_accounts l where l.teacher_id=t.id)
 union all select g.id,g.name,g.code from public.guardians g where p_role='guardian' and g.active and not exists(select 1 from public.attendance_accounts l where l.guardian_id=g.id)
 order by 2,3;
end $$;
revoke all on function public.provision_candidates(text) from public,anon;
grant execute on function public.provision_candidates(text) to authenticated;
-- Server-only reads for Edge Function authorization and duplicate checking.
grant select on public.profiles,public.admissions,public.teachers,public.guardians,public.attendance_accounts to service_role;
-- Only server service role can commit a newly invited Auth identity and directory link.
-- Actor is supplied by the edge function after verifying the user's bearer token.
create or replace function public.commit_invited_account(p_actor uuid,p_user uuid,p_role text,p_record uuid) returns void language plpgsql security definer set search_path='' as $$
declare v_name text;
begin
 if not exists(select 1 from public.profiles where id=p_actor and role='admin' and active for share) then raise exception 'Admin required'; end if;
 case p_role
 when 'student' then select name into v_name from public.admissions where id=p_record and active for update;
 when 'teacher' then select name into v_name from public.teachers where id=p_record and active for update;
 when 'guardian' then select name into v_name from public.guardians where id=p_record and active for update;
 else raise exception 'Invalid role'; end case;
 if v_name is null then raise exception 'Directory record unavailable'; end if;
 insert into public.profiles(id,role,active,display_name) values(p_user,p_role,true,v_name);
 insert into public.attendance_accounts(profile_id,admission_id,teacher_id,guardian_id) values(p_user,case when p_role='student' then p_record end,case when p_role='teacher' then p_record end,case when p_role='guardian' then p_record end);
end $$;
revoke all on function public.commit_invited_account(uuid,uuid,text,uuid) from public,anon,authenticated;
grant execute on function public.commit_invited_account(uuid,uuid,text,uuid) to service_role;
commit;

-- Additive v1.3.7 migration; run in Supabase SQL Editor as owner.
begin;
create or replace function public.academy_dashboard() returns jsonb
language plpgsql stable security definer set search_path='' as $$
declare r text := public.attendance_role(); today date := (now() at time zone 'Asia/Kolkata')::date; m date; result jsonb;
begin
 if r is null or r not in ('admin','teacher','student','guardian') then raise exception 'Active account required'; end if;
 m := date_trunc('month',today::timestamp)::date;
 if r='admin' then return public.admin_month_report(m); end if;
 if r='teacher' then
 return jsonb_build_object('batches',(select count(*) from public.my_academy_batches()),'classes',(select count(*) from public.class_routine c join public.attendance_accounts a on a.teacher_id=c.teacher_id where a.profile_id=auth.uid() and c.weekday=extract(isodow from today) and not c.cancelled and public.can_mark(c.batch_id)));
 end if;
 select jsonb_build_object('children',(select count(*) from public.admissions s where public.classroom_child(s.id)), 'present',count(*) filter(where a.status='Present'), 'late',count(*) filter(where a.status='Late'), 'absent',count(*) filter(where a.status='Absent'), 'leave',count(*) filter(where a.status='Leave')) into result from public.attendance a where a.day>=m and a.day<=today and public.classroom_child(a.admission_id);
 return result || jsonb_build_object('homework',(select count(*) from public.classroom_posts p where p.kind='Homework' and p.deadline>=today and public.classroom_read(p.batch_id) and exists(select 1 from public.batch_students bs where bs.batch_id=p.batch_id and public.classroom_child(bs.admission_id) and not exists(select 1 from public.classroom_submissions s where s.post_id=p.id and s.student_id=bs.admission_id))));
end $$;
revoke all on function public.academy_dashboard() from public,anon;
grant execute on function public.academy_dashboard() to authenticated;
commit;

-- Policy helper permissions: required for authenticated RLS evaluation.
revoke execute on function public.attendance_role(), public.classroom_read(uuid), public.exam_staff(uuid,uuid) from public, anon;
grant execute on function public.attendance_role(), public.classroom_read(uuid), public.exam_staff(uuid,uuid) to authenticated;

begin;
alter table public.study_files add column if not exists post_id uuid references public.classroom_posts(id) on delete restrict;
create index if not exists study_files_post_idx on public.study_files(post_id);
create or replace function public.study_link_allowed(p_post uuid,p_batch uuid,p_subject uuid) returns boolean language sql stable security definer set search_path='' as $$ select p_post is null or exists(select 1 from public.classroom_posts p where p.id=p_post and p.kind='Study materials' and p.batch_id=p_batch and p.subject_id=p_subject and public.classroom_read(p.batch_id) and coalesce(public.exam_staff(p.batch_id,p.subject_id),false)) $$;
revoke all on function public.study_link_allowed(uuid,uuid,uuid) from public,anon;
grant execute on function public.study_link_allowed(uuid,uuid,uuid) to authenticated;
drop policy if exists study_insert on public.study_files;
create policy study_insert on public.study_files for insert to authenticated with check (author=auth.uid() and coalesce(public.exam_staff(batch_id,subject_id),false) and public.classroom_read(batch_id) and public.study_link_allowed(post_id,batch_id,subject_id));
create or replace function public.study_linked_list() returns table(id uuid,title text,mime text,batch text,subject text,post_id uuid,post_title text) language sql stable security definer set search_path='' as $$ select f.id,f.title,f.mime,b.name,s.name,f.post_id,p.title from public.study_files f join public.academic_batches b on b.id=f.batch_id join public.academic_subjects s on s.id=f.subject_id left join public.classroom_posts p on p.id=f.post_id where public.classroom_read(f.batch_id) and exists(select 1 from storage.objects o where o.bucket_id='study-materials' and o.name=f.id::text) order by f.created_at desc limit 200 $$;
revoke all on function public.study_linked_list() from public,anon;
grant execute on function public.study_linked_list() to authenticated;
commit;
begin;
create or replace function public.admin_student_overview(p_id uuid) returns jsonb
language plpgsql stable security definer set search_path='' as $$
declare base jsonb; net numeric; paid numeric; exams bigint; marks bigint; full_marks bigint;
begin
 if public.attendance_role() is distinct from 'admin' then raise exception 'Not allowed' using errcode='42501'; end if;
 base := public.admin_student_summary(p_id);
 select coalesce(sum(c.amount-c.discount),0) into net from public.fee_charges c where c.admission_id=p_id;
 select coalesce(sum(p.amount),0) into paid from public.fee_payments p join public.fee_charges c on c.id=p.charge_id where c.admission_id=p_id;
 select count(*),coalesce(sum(m.marks),0),coalesce(sum(e.full_marks),0) into exams,marks,full_marks from public.academy_marks m join public.academy_exams e on e.id=m.exam_id where m.student_id=p_id and e.published;
 return base || jsonb_build_object('net_fee',net,'paid_fee',paid,'due_fee',net-paid,'exam_count',exams,'exam_marks',marks,'exam_full',full_marks);
end $$;
revoke all on function public.admin_student_overview(uuid) from public,anon;
grant execute on function public.admin_student_overview(uuid) to authenticated;
commit;
