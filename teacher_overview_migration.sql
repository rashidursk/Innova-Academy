begin;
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
commit;
