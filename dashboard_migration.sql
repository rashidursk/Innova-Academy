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
