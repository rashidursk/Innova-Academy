begin;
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
