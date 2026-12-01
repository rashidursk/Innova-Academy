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
