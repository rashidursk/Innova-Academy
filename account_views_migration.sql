begin;
create or replace function public.my_academy_batches() returns table(name text,session text,timing text,subjects text) language sql stable security definer set search_path='' as $$
select b.name,b.session,b.timing,coalesce((select string_agg(s.name,', ' order by s.name) from public.teacher_subjects ts join public.academic_subjects s on s.id=ts.subject_id and s.active where ts.teacher_id=t.id),'') from public.attendance_accounts a join public.teachers t on t.id=a.teacher_id and t.active join public.batch_teachers bt on bt.teacher_id=t.id join public.academic_batches b on b.id=bt.batch_id and b.active where a.profile_id=auth.uid() and public.attendance_role()='teacher' order by b.name $$;
create or replace function public.my_academy_children() returns table(name text,class_name text,batch text) language sql stable security definer set search_path='' as $$
select s.name,s.class_name,coalesce((select string_agg(b.name,', ' order by b.name) from public.batch_students bs join public.academic_batches b on b.id=bs.batch_id and b.active where bs.admission_id=s.id),'') from public.attendance_accounts a join public.guardians g on g.id=a.guardian_id and g.active join public.guardian_admissions ga on ga.guardian_id=g.id join public.admissions s on s.id=ga.admission_id and s.active where a.profile_id=auth.uid() and public.attendance_role()='guardian' order by s.name $$;
revoke all on function public.my_academy_batches(),public.my_academy_children() from public,anon;
grant execute on function public.my_academy_batches(),public.my_academy_children() to authenticated;
commit;
