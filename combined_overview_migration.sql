-- INNOVA v1.9.0 incremental migration; requires existing v1.7.8 database.
begin;

-- student_overview_migration.sql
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

-- teacher_overview_migration.sql
create or replace function public.admin_teacher_overview(p_id uuid) returns jsonb
language plpgsql stable security definer set search_path='' as $$
begin
 if public.attendance_role() is distinct from 'admin' then raise exception 'Admin required' using errcode='42501'; end if;
 if not exists(select 1 from public.teachers where id=p_id) then raise exception 'Teacher not found'; end if;
 return jsonb_build_object(
 'batches',coalesce((select jsonb_agg(b.name order by b.name) from public.batch_teachers t join public.academic_batches b on b.id=t.batch_id where t.teacher_id=p_id and b.active),'[]'::jsonb),
 'subjects',coalesce((select jsonb_agg(s.name order by s.name) from public.teacher_subjects t join public.academic_subjects s on s.id=t.subject_id where t.teacher_id=p_id and s.active),'[]'::jsonb),
 'students',(select count(distinct a.id) from public.batch_teachers t join public.academic_batches b on b.id=t.batch_id and b.active join public.batch_students bs on bs.batch_id=b.id join public.admissions a on a.id=bs.admission_id and a.active where t.teacher_id=p_id),
 'weekly_classes',(select count(*) from public.class_routine r join public.academic_batches b on b.id=r.batch_id and b.active join public.academic_subjects s on s.id=r.subject_id and s.active where r.teacher_id=p_id and not r.cancelled),
 'attendance_records',(select count(*) from public.attendance r join public.attendance_accounts a on a.profile_id=r.updated_by where a.teacher_id=p_id),
 'account_status',coalesce((select case when p.active then 'Active' else 'Inactive' end from public.attendance_accounts a join public.profiles p on p.id=a.profile_id where a.teacher_id=p_id),'Not Linked'));
end $$;
revoke all on function public.admin_teacher_overview(uuid) from public,anon;
grant execute on function public.admin_teacher_overview(uuid) to authenticated;

-- guardian_overview_migration.sql
create or replace function public.my_guardian_overview() returns jsonb
language sql stable security definer set search_path='' as $$
select coalesce(jsonb_agg(jsonb_build_object('id',s.id,'name',s.name,'class_name',s.class_name,
'batch',coalesce((select string_agg(b.name,', ' order by b.name) from public.batch_students bs join public.academic_batches b on b.id=bs.batch_id and b.active where bs.admission_id=s.id),''),
'present',att.present,'absent',att.absent,'late',att.late,'leave',att.leave,
'net_fee',fees.net,'paid_fee',pay.paid,'due_fee',fees.net-pay.paid,
'exam_count',ex.n,'exam_marks',ex.marks,'exam_full',ex.full_marks,
'homework',posts.homework,'materials',posts.materials) order by s.name,s.id),'[]'::jsonb)
from public.admissions s
cross join lateral (select count(*) filter(where status='Present') present,count(*) filter(where status='Absent') absent,count(*) filter(where status='Late') late,count(*) filter(where status='Leave') leave from public.attendance where admission_id=s.id) att
cross join lateral (select coalesce(sum(amount-discount),0) net from public.fee_charges where admission_id=s.id) fees
cross join lateral (select coalesce(sum(p.amount),0) paid from public.fee_payments p join public.fee_charges c on c.id=p.charge_id where c.admission_id=s.id) pay
cross join lateral (select count(*) n,coalesce(sum(m.marks),0) marks,coalesce(sum(e.full_marks),0) full_marks from public.academy_marks m join public.academy_exams e on e.id=m.exam_id and e.published where m.student_id=s.id) ex
cross join lateral (select count(*) filter(where p.kind='Homework' and p.deadline>=current_date) homework,count(*) filter(where p.kind='Study materials') materials from public.classroom_posts p where exists(select 1 from public.batch_students bs join public.academic_batches b on b.id=bs.batch_id and b.active where bs.admission_id=s.id and bs.batch_id=p.batch_id)) posts
where public.attendance_role()='guardian' and s.active and public.classroom_child(s.id);
$$;
revoke all on function public.my_guardian_overview() from public,anon;
grant execute on function public.my_guardian_overview() to authenticated;

commit;
